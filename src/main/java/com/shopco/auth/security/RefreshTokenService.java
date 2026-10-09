package com.shopco.auth.security;

import com.shopco.auth.domain.RefreshToken;
import com.shopco.auth.repository.RefreshTokenRepository;
import com.shopco.shared.exception.InvalidRefreshTokenException;
import com.shopco.user.domain.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository
            refreshTokenRepository;

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final long refreshTokenDays;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,

            @Value("${security.refresh-token.days}")
            long refreshTokenDays
    ) {

        this.refreshTokenRepository =
                refreshTokenRepository;

        this.refreshTokenDays =
                refreshTokenDays;
    }

    /*
     * =========================================================
     * ISSUE NEW TOKEN FAMILY
     * =========================================================
     */

    @Transactional
    public IssuedRefreshToken issue(
            User user
    ) {

        UUID familyId =
                UUID.randomUUID();

        return createToken(
                user,
                familyId
        );
    }

    /*
     * =========================================================
     * ROTATE REFRESH TOKEN
     * =========================================================
     *
     * Rotation contract:
     *
     * current token
     *      ↓
     * database row locked
     *      ↓
     * verify active / not expired
     *      ↓
     * create replacement
     *      ↓
     * revoke current token
     *
     *
     * Concurrent use of the SAME token:
     *
     * Request A
     *      ↓
     * gets PESSIMISTIC_WRITE lock
     *      ↓
     * creates replacement
     *      ↓
     * revokes original
     *      ↓
     * commits
     *
     * Request B
     *      ↓
     * waits
     *      ↓
     * gets row after A commits
     *      ↓
     * sees original is revoked
     *      ↓
     * reuse detected
     *      ↓
     * entire family revoked
     *      ↓
     * request rejected
     * =========================================================
     */

    @Transactional(
            noRollbackFor =
                    InvalidRefreshTokenException.class
    )
    public IssuedRefreshToken rotate(
            String rawToken
    ) {

        if (rawToken == null
                || rawToken.isBlank()) {

            throw new InvalidRefreshTokenException();
        }

        String currentHash =
                hash(
                        rawToken
                );

        /*
         * CRITICAL:
         *
         * This must be a PESSIMISTIC_WRITE lookup.
         *
         * An ordinary SELECT would allow two
         * concurrent rotations to both observe the
         * token as valid.
         */
        RefreshToken existing =
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
                        .orElseThrow(
                                InvalidRefreshTokenException::new
                        );

        /*
         * =========================================================
         * TOKEN REUSE DETECTION
         * =========================================================
         *
         * A revoked refresh token has already been
         * consumed.
         *
         * Presenting it again indicates:
         *
         * - duplicated request
         * - replay
         * - stolen refresh token
         * - concurrent reuse
         *
         * Revoke the entire token family.
         */
        if (existing.isRevoked()) {

            refreshTokenRepository
                    .revokeFamily(
                            existing.getFamilyId(),
                            Instant.now()
                    );

            throw new InvalidRefreshTokenException();
        }

        /*
         * =========================================================
         * EXPIRATION
         * =========================================================
         */

        if (existing.isExpired()) {

            existing.revoke();

            throw new InvalidRefreshTokenException();
        }

        /*
         * =========================================================
         * CREATE REPLACEMENT
         * =========================================================
         *
         * The new token remains in the same family.
         */
        IssuedRefreshToken replacement =
                createToken(
                        existing.getUser(),
                        existing.getFamilyId()
                );

        /*
         * =========================================================
         * REVOKE CURRENT TOKEN
         * =========================================================
         *
         * Store the replacement token hash so the
         * rotation chain is traceable internally.
         */
        existing.revoke(
                hash(
                        replacement.rawToken()
                )
        );

        return replacement;
    }

    /*
     * =========================================================
     * LOGOUT / FAMILY REVOCATION
     * =========================================================
     */

    @Transactional
    public void revokeFamily(
            String rawToken
    ) {

        if (rawToken == null
                || rawToken.isBlank()) {

            return;
        }

        String tokenHash =
                hash(
                        rawToken
                );

        refreshTokenRepository
                .findByTokenHash(
                        tokenHash
                )
                .ifPresent(
                        token ->
                                refreshTokenRepository
                                        .revokeFamily(
                                                token.getFamilyId(),
                                                Instant.now()
                                        )
                );
    }

    /*
     * =========================================================
     * CREATE TOKEN
     * =========================================================
     */

    private IssuedRefreshToken createToken(
            User user,
            UUID familyId
    ) {

        String rawToken =
                generateSecureToken();

        String tokenHash =
                hash(
                        rawToken
                );

        Instant expiresAt =
                Instant.now()
                        .plus(
                                Duration.ofDays(
                                        refreshTokenDays
                                )
                        );

        RefreshToken refreshToken =
                new RefreshToken(
                        user,
                        tokenHash,
                        familyId,
                        expiresAt
                );

        refreshTokenRepository
                .save(
                        refreshToken
                );

        return new IssuedRefreshToken(
                rawToken,
                user,
                expiresAt
        );
    }

    /*
     * =========================================================
     * SECURE TOKEN GENERATION
     * =========================================================
     */

    private String generateSecureToken() {

        byte[] bytes =
                new byte[32];

        secureRandom.nextBytes(
                bytes
        );

        return Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        bytes
                );
    }

    /*
     * =========================================================
     * TOKEN HASHING
     * =========================================================
     *
     * Only SHA-256 hashes are persisted.
     *
     * The raw refresh token exists only on the
     * client side.
     */
    private String hash(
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

            throw new IllegalStateException(
                    "SHA-256 is not available.",
                    exception
            );
        }
    }

    public record IssuedRefreshToken(
            String rawToken,
            User user,
            Instant expiresAt
    ) {
    }
}