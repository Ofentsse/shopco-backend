package com.shopco.auth.security;

import com.shopco.auth.domain.RefreshToken;
import com.shopco.auth.repository.RefreshTokenRepository;
import com.shopco.shared.exception.InvalidRefreshTokenException;
import com.shopco.user.domain.User;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Lock;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenConcurrencyContractTest {

    private static final String RAW_TOKEN =
            "test-refresh-token-original";

    private static final long REFRESH_TOKEN_DAYS =
            30L;

    @Mock
    private RefreshTokenRepository
            refreshTokenRepository;

    @Mock
    private User
            user;

    private RefreshTokenService
            refreshTokenService;

    private UUID familyId;

    @BeforeEach
    void setUp() {

        familyId =
                UUID.randomUUID();

        refreshTokenService =
                new RefreshTokenService(
                        refreshTokenRepository,
                        REFRESH_TOKEN_DAYS
                );
    }

    /*
     * =========================================================
     * CONTRACT 1
     *
     * ROTATION MUST USE A DATABASE WRITE LOCK.
     * =========================================================
     */

    @Test
    void rotationLookupShouldDeclarePessimisticWriteLock()
            throws NoSuchMethodException {

        Method method =
                RefreshTokenRepository.class
                        .getMethod(
                                "findByTokenHashForUpdate",
                                String.class
                        );

        Lock lock =
                method.getAnnotation(
                        Lock.class
                );

        assertNotNull(
                lock
        );

        assertEquals(
                LockModeType.PESSIMISTIC_WRITE,
                lock.value()
        );
    }

    /*
     * =========================================================
     * CONTRACT 2
     *
     * Successful rotation:
     *
     * - locks original token
     * - creates exactly one replacement
     * - keeps same user
     * - keeps same family
     * - revokes original
     * =========================================================
     */

    @Test
    void rotateShouldCreateReplacementAndRevokeOriginalToken() {

        String currentHash =
                hash(
                        RAW_TOKEN
                );

        RefreshToken original =
                new RefreshToken(
                        user,
                        currentHash,
                        familyId,
                        Instant.now()
                                .plusSeconds(
                                        3600
                                )
                );

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
        ).thenReturn(
                Optional.of(
                        original
                )
        );

        when(
                refreshTokenRepository
                        .save(
                                any(RefreshToken.class)
                        )
        ).thenAnswer(
                invocation ->
                        invocation.getArgument(
                                0
                        )
        );

        RefreshTokenService.IssuedRefreshToken result =
                refreshTokenService
                        .rotate(
                                RAW_TOKEN
                        );

        assertNotNull(
                result
        );

        assertNotNull(
                result.rawToken()
        );

        assertFalse(
                result.rawToken().isBlank()
        );

        assertNotEquals(
                RAW_TOKEN,
                result.rawToken()
        );

        assertSame(
                user,
                result.user()
        );

        assertTrue(
                result.expiresAt()
                        .isAfter(
                                Instant.now()
                        )
        );

        /*
         * Original token is single-use and must
         * now be revoked.
         */
        assertTrue(
                original.isRevoked()
        );

        assertNotNull(
                original.getRevokedAt()
        );

        /*
         * Capture persisted replacement token.
         */
        ArgumentCaptor<RefreshToken>
                replacementCaptor =
                ArgumentCaptor.forClass(
                        RefreshToken.class
                );

        verify(
                refreshTokenRepository
        ).save(
                replacementCaptor.capture()
        );

        RefreshToken replacement =
                replacementCaptor.getValue();

        assertSame(
                user,
                replacement.getUser()
        );

        assertEquals(
                familyId,
                replacement.getFamilyId()
        );

        assertEquals(
                hash(
                        result.rawToken()
                ),
                replacement.getTokenHash()
        );

        assertFalse(
                replacement.isRevoked()
        );

        /*
         * Rotation lookup must use the locked
         * repository method.
         */
        verify(
                refreshTokenRepository
        ).findByTokenHashForUpdate(
                currentHash
        );

        /*
         * Normal unlocked lookup must not be used
         * during token rotation.
         */
        verify(
                refreshTokenRepository,
                never()
        ).findByTokenHash(
                currentHash
        );

        /*
         * Valid first use is not token reuse,
         * therefore the family remains active.
         */
        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                eq(familyId),
                any(Instant.class)
        );
    }

    /*
     * =========================================================
     * CONTRACT 3
     *
     * SIMULTANEOUS SAME-TOKEN ROTATION
     *
     * Serialized result:
     *
     * Request A:
     * succeeds
     *
     * Request B:
     * waits for lock
     * then sees revoked original
     * detects reuse
     * revokes entire family
     * fails
     * =========================================================
     */

    @Test
    void secondSerializedRotationOfSameTokenShouldDetectReuseAndRevokeFamily() {

        String currentHash =
                hash(
                        RAW_TOKEN
                );

        RefreshToken original =
                new RefreshToken(
                        user,
                        currentHash,
                        familyId,
                        Instant.now()
                                .plusSeconds(
                                        3600
                                )
                );

        /*
         * Both serialized transactions ultimately
         * load the same persistent token row.
         *
         * First call sees it active.
         *
         * First rotation revokes it.
         *
         * Second call receives the same entity in
         * its now-revoked state.
         */
        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
        ).thenReturn(
                Optional.of(
                        original
                ),
                Optional.of(
                        original
                )
        );

        when(
                refreshTokenRepository
                        .save(
                                any(RefreshToken.class)
                        )
        ).thenAnswer(
                invocation ->
                        invocation.getArgument(
                                0
                        )
        );

        /*
         * =========================================================
         * REQUEST A WINS
         * =========================================================
         */

        RefreshTokenService.IssuedRefreshToken winner =
                refreshTokenService
                        .rotate(
                                RAW_TOKEN
                        );

        assertNotNull(
                winner
        );

        assertTrue(
                original.isRevoked()
        );

        /*
         * =========================================================
         * REQUEST B CONTINUES AFTER A COMMITS
         * =========================================================
         */

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        RAW_TOKEN
                                )
        );

        /*
         * Only Request A is allowed to create a
         * replacement token.
         */
        verify(
                refreshTokenRepository,
                times(1)
        ).save(
                any(RefreshToken.class)
        );

        /*
         * Both requests use the locked lookup.
         */
        verify(
                refreshTokenRepository,
                times(2)
        ).findByTokenHashForUpdate(
                currentHash
        );

        /*
         * Request B detects reuse and revokes
         * the entire family.
         */
        verify(
                refreshTokenRepository,
                times(1)
        ).revokeFamily(
                eq(familyId),
                any(Instant.class)
        );
    }

    /*
     * =========================================================
     * CONTRACT 4
     *
     * DIRECT REUSE OF A PREVIOUSLY REVOKED TOKEN
     *
     * Must:
     *
     * - reject refresh
     * - revoke entire family
     * - not create another token
     * =========================================================
     */

    @Test
    void revokedTokenReuseShouldRevokeEntireFamilyAndFail() {

        String currentHash =
                hash(
                        RAW_TOKEN
                );

        RefreshToken revokedToken =
                new RefreshToken(
                        user,
                        currentHash,
                        familyId,
                        Instant.now()
                                .plusSeconds(
                                        3600
                                )
                );

        revokedToken.revoke();

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
        ).thenReturn(
                Optional.of(
                        revokedToken
                )
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        RAW_TOKEN
                                )
        );

        verify(
                refreshTokenRepository
        ).revokeFamily(
                eq(familyId),
                any(Instant.class)
        );

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(RefreshToken.class)
        );
    }

    /*
     * =========================================================
     * CONTRACT 5
     *
     * EXPIRED TOKEN
     *
     * Must:
     *
     * - be revoked
     * - fail
     * - not create replacement
     *
     * Expiration by itself is not replay/reuse,
     * therefore family-wide revocation is not
     * required.
     * =========================================================
     */

    @Test
    void expiredTokenShouldBeRevokedAndRejectedWithoutReplacement() {

        String currentHash =
                hash(
                        RAW_TOKEN
                );

        RefreshToken expiredToken =
                new RefreshToken(
                        user,
                        currentHash,
                        familyId,
                        Instant.now()
                                .minusSeconds(
                                        60
                                )
                );

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
        ).thenReturn(
                Optional.of(
                        expiredToken
                )
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        RAW_TOKEN
                                )
        );

        assertTrue(
                expiredToken.isRevoked()
        );

        assertNotNull(
                expiredToken.getRevokedAt()
        );

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(RefreshToken.class)
        );

        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                eq(familyId),
                any(Instant.class)
        );
    }

    /*
     * =========================================================
     * CONTRACT 6
     *
     * UNKNOWN TOKEN
     *
     * Must fail without creating any replacement
     * or changing a token family.
     * =========================================================
     */

    @Test
    void unknownTokenShouldFailWithoutIssuingReplacement() {

        String currentHash =
                hash(
                        RAW_TOKEN
                );

        when(
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        RAW_TOKEN
                                )
        );

        verify(
                refreshTokenRepository,
                never()
        ).save(
                any(RefreshToken.class)
        );

        verify(
                refreshTokenRepository,
                never()
        ).revokeFamily(
                any(UUID.class),
                any(Instant.class)
        );
    }

    /*
     * =========================================================
     * CONTRACT 7
     *
     * BLANK TOKEN
     *
     * Reject before touching persistence.
     * =========================================================
     */

    @Test
    void blankTokenShouldBeRejectedBeforeRepositoryLookup() {

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshTokenService
                                .rotate(
                                        "   "
                                )
        );

        verifyNoInteractions(
                refreshTokenRepository
        );
    }

    /*
     * =========================================================
     * HASH HELPER
     * =========================================================
     */

    private String hash(
            String value
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            return HexFormat
                    .of()
                    .formatHex(
                            digest.digest(
                                    value.getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            )
                    );

        } catch (
                NoSuchAlgorithmException exception
        ) {

            throw new IllegalStateException(
                    exception
            );
        }
    }
}