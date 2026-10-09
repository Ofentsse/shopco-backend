package com.shopco.auth.security;

import com.shopco.auth.domain.RefreshToken;
import com.shopco.auth.repository.RefreshTokenRepository;
import com.shopco.shared.exception.InvalidRefreshTokenException;
import com.shopco.user.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final long REFRESH_TOKEN_DAYS =
            30;

    @Mock
    private RefreshTokenRepository
            refreshTokenRepository;

    @Mock
    private User user;

    @Mock
    private RefreshToken existingToken;

    private RefreshTokenService
            refreshTokenService;

    @BeforeEach
    void setUp() {

        refreshTokenService =
                new RefreshTokenService(
                        refreshTokenRepository,
                        REFRESH_TOKEN_DAYS
                );
    }

    /*
     * =========================================================
     * ISSUE
     * =========================================================
     */

    @Test
    void issueShouldCreateAndPersistNewRefreshToken() {

        Instant before =
                Instant.now();

        RefreshTokenService.IssuedRefreshToken result =
                refreshTokenService.issue(
                        user
                );

        Instant after =
                Instant.now();

        assertNotNull(
                result
        );

        assertNotNull(
                result.rawToken()
        );

        assertFalse(
                result.rawToken().isBlank()
        );

        assertSame(
                user,
                result.user()
        );

        assertNotNull(
                result.expiresAt()
        );

        assertTrue(
                result.expiresAt()
                        .isAfter(
                                before
                        )
        );

        assertTrue(
                result.expiresAt()
                        .isAfter(
                                after
                        )
        );

        /*
         * 32 random bytes encoded using
         * Base64 URL encoding without padding
         * results in a 43-character token.
         */
        assertEquals(
                43,
                result.rawToken()
                        .length()
        );

        verify(
                refreshTokenRepository
        ).save(
                any(
                        RefreshToken.class
                )
        );
    }

    /*
     * =========================================================
     * UNKNOWN TOKEN
     *
     * Rotation now uses the pessimistic-locking
     * repository lookup.
     * =========================================================
     */

    @Test
    void rotateShouldRejectUnknownToken() {

        String rawToken =
                "unknown-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                tokenHash
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        rawToken
                                )
        );

        verify(
                refreshTokenRepository
        ).findByTokenHashForUpdate(
                tokenHash
        );

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(
                        RefreshToken.class
                )
        );

        /*
         * Rotation must never use the ordinary,
         * non-locking token lookup.
         */
        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHash(
                tokenHash
        );
    }

    /*
     * =========================================================
     * REUSE DETECTION
     *
     * A revoked token presented again must:
     *
     * - be detected while holding the row lock
     * - revoke the entire token family
     * - reject the refresh request
     * - issue no replacement token
     * =========================================================
     */

    @Test
    void rotateShouldRevokeFamilyWhenRevokedTokenIsReused() {

        String rawToken =
                "previously-used-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        UUID familyId =
                UUID.randomUUID();

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                tokenHash
                        )
        ).thenReturn(
                Optional.of(
                        existingToken
                )
        );

        when(
                existingToken.isRevoked()
        ).thenReturn(
                true
        );

        when(
                existingToken.getFamilyId()
        ).thenReturn(
                familyId
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        rawToken
                                )
        );

        verify(
                refreshTokenRepository
        ).findByTokenHashForUpdate(
                tokenHash
        );

        verify(
                refreshTokenRepository
        ).revokeFamily(
                eq(
                        familyId
                ),
                any(
                        Instant.class
                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(
                        RefreshToken.class
                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHash(
                tokenHash
        );
    }

    /*
     * =========================================================
     * EXPIRED TOKEN
     *
     * Expired refresh token:
     *
     * - is loaded using the write lock
     * - is revoked
     * - is rejected
     * - does not create a replacement
     * =========================================================
     */

    @Test
    void rotateShouldRevokeAndRejectExpiredToken() {

        String rawToken =
                "expired-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                tokenHash
                        )
        ).thenReturn(
                Optional.of(
                        existingToken
                )
        );

        when(
                existingToken.isRevoked()
        ).thenReturn(
                false
        );

        when(
                existingToken.isExpired()
        ).thenReturn(
                true
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        rawToken
                                )
        );

        verify(
                refreshTokenRepository
        ).findByTokenHashForUpdate(
                tokenHash
        );

        verify(
                existingToken
        ).revoke();

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(
                        RefreshToken.class
                )
        );

        /*
         * Expiration alone is not evidence of
         * replay/reuse, therefore the entire family
         * is not revoked.
         */
        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                any(
                        UUID.class
                ),
                any(
                        Instant.class
                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHash(
                tokenHash
        );
    }

    /*
     * =========================================================
     * SUCCESSFUL ROTATION
     *
     * Valid current token:
     *
     * - loaded with PESSIMISTIC_WRITE
     * - replacement created
     * - replacement remains in same family
     * - original token revoked
     * - original linked to replacement hash
     * =========================================================
     */

    @Test
    void rotateShouldIssueReplacementAndRevokeOldToken() {

        String rawToken =
                "valid-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        UUID familyId =
                UUID.randomUUID();

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                tokenHash
                        )
        ).thenReturn(
                Optional.of(
                        existingToken
                )
        );

        when(
                existingToken.isRevoked()
        ).thenReturn(
                false
        );

        when(
                existingToken.isExpired()
        ).thenReturn(
                false
        );

        when(
                existingToken.getUser()
        ).thenReturn(
                user
        );

        when(
                existingToken.getFamilyId()
        ).thenReturn(
                familyId
        );

        RefreshTokenService.IssuedRefreshToken result =
                refreshTokenService
                        .rotate(
                                rawToken
                        );

        assertNotNull(
                result
        );

        assertNotNull(
                result.rawToken()
        );

        assertFalse(
                result.rawToken()
                        .isBlank()
        );

        assertSame(
                user,
                result.user()
        );

        /*
         * The replacement must be a different raw
         * credential from the presented token.
         */
        assertFalse(
                rawToken.equals(
                        result.rawToken()
                )
        );

        verify(
                refreshTokenRepository
        ).findByTokenHashForUpdate(
                tokenHash
        );

        verify(
                refreshTokenRepository
        ).save(
                any(
                        RefreshToken.class
                )
        );

        /*
         * Old token must be revoked and linked
         * to the SHA-256 hash of its replacement.
         */
        ArgumentCaptor<String>
                replacementHashCaptor =
                ArgumentCaptor.forClass(
                        String.class
                );

        verify(
                existingToken
        ).revoke(
                replacementHashCaptor
                        .capture()
        );

        assertEquals(
                sha256(
                        result.rawToken()
                ),
                replacementHashCaptor
                        .getValue()
        );

        /*
         * Successful first rotation is not reuse,
         * so the family remains valid.
         */
        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                any(
                        UUID.class
                ),
                any(
                        Instant.class
                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHash(
                tokenHash
        );
    }

    /*
     * =========================================================
     * LOGOUT / FAMILY REVOCATION
     *
     * Logout does NOT rotate a token.
     *
     * It only needs to locate the token family,
     * so the ordinary lookup remains correct here.
     * =========================================================
     */

    @Test
    void revokeFamilyShouldRevokeFamilyWhenTokenExists() {

        String rawToken =
                "logout-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        UUID familyId =
                UUID.randomUUID();

        when(
                refreshTokenRepository
                        .findByTokenHash(
                                tokenHash
                        )
        ).thenReturn(
                Optional.of(
                        existingToken
                )
        );

        when(
                existingToken.getFamilyId()
        ).thenReturn(
                familyId
        );

        refreshTokenService
                .revokeFamily(
                        rawToken
                );

        verify(
                refreshTokenRepository
        ).findByTokenHash(
                tokenHash
        );

        verify(
                refreshTokenRepository
        ).revokeFamily(
                eq(
                        familyId
                ),
                any(
                        Instant.class
                )
        );

        /*
         * Logout does not perform rotation,
         * therefore the locking lookup is not
         * required.
         */
        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHashForUpdate(
                tokenHash
        );
    }

    @Test
    void revokeFamilyShouldDoNothingWhenTokenDoesNotExist() {

        String rawToken =
                "non-existent-refresh-token";

        String tokenHash =
                sha256(
                        rawToken
                );

        when(
                refreshTokenRepository
                        .findByTokenHash(
                                tokenHash
                        )
        ).thenReturn(
                Optional.empty()
        );

        refreshTokenService
                .revokeFamily(
                        rawToken
                );

        verify(
                refreshTokenRepository
        ).findByTokenHash(
                tokenHash
        );

        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                any(
                        UUID.class
                ),
                any(
                        Instant.class
                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHashForUpdate(
                tokenHash
        );
    }

    /*
     * =========================================================
     * TEST HASH HELPER
     * =========================================================
     */

    private String sha256(
            String value
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hash =
                    digest.digest(
                            value.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(
                            hash
                    );

        } catch (
                NoSuchAlgorithmException exception
        ) {

            throw new AssertionError(
                    exception
            );
        }
    }
}