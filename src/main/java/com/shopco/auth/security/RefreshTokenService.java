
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

    private static final int TOKEN_RANDOM_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final long refreshTokenDays;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,

            @Value("${security.refresh-token.days}")
            long refreshTokenDays
    ) {

        if (refreshTokenDays <= 0) {
            throw new IllegalStateException(
                    "Refresh-token lifetime must be positive."
            );
        }

        this.refreshTokenRepository =
                refreshTokenRepository;

        this.refreshTokenDays =
                refreshTokenDays;
    }

    /*
     * Issue a new refresh-token family.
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
     * Rotate a single-use refresh token.
     *
     * The repository uses PESSIMISTIC_WRITE
     * locking to serialize concurrent rotations.
     *
     * Reuse of a revoked token invalidates
     * the entire token family.
     */
    @Transactional(
            noRollbackFor =
                    InvalidRefreshTokenException.class
    )
    public IssuedRefreshToken rotate(
            String rawToken
    ) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        String currentHash =
                hash(rawToken);

        RefreshToken existing =
                refreshTokenRepository
                        .findByTokenHashForUpdate(
                                currentHash
                        )
                        .orElseThrow(
                                InvalidRefreshTokenException::new
                        );

        /*
         * REUSE DETECTION
         *
         * The original token was already consumed.
         * Revoke all active tokens in its family.
         */
        if (existing.isRevoked()) {

            refreshTokenRepository.revokeFamily(
                    existing.getFamilyId(),
                    Instant.now()
            );

            throw new InvalidRefreshTokenException();
        }

        /*
         * EXPIRATION
         *
         * Persist revocation before rejecting
         * the expired refresh token.
         */
        if (existing.isExpired()) {

            existing.revoke();

            throw new InvalidRefreshTokenException();
        }

        /*
         * Create a replacement token within
         * the same token family.
         */
        IssuedRefreshToken replacement =
                createToken(
                        existing.getUser(),
                        existing.getFamilyId()
                );

        /*
         * Revoke the consumed token and record
         * the replacement token hash.
         */
        existing.revoke(
                hash(
                        replacement.rawToken()
                )
        );

        return replacement;
    }

    /*
     * Revoke an entire token family.
     *
     * Used by logout and invalid-session
     * handling.
     */
    @Transactional
    public void revokeFamily(
            String rawToken
    ) {

        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        String tokenHash =
                hash(rawToken);

        refreshTokenRepository
                .findByTokenHash(tokenHash)
                .ifPresent(token ->
                        refreshTokenRepository.revokeFamily(
                                token.getFamilyId(),
                                Instant.now()
                        )
                );
    }

    /*
     * Create a cryptographically random
     * refresh token and persist its hash.
     */
    private IssuedRefreshToken createToken(
            User user,
            UUID familyId
    ) {

        String rawToken =
                generateSecureToken();

        String tokenHash =
                hash(rawToken);

        Instant expiresAt =
                Instant.now().plus(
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

        refreshTokenRepository.save(
                refreshToken
        );

        return new IssuedRefreshToken(
                rawToken,
                user,
                expiresAt
        );
    }

    /*
     * Generate 256 bits of randomness.
     *
     * URL-safe Base64 encoding without padding.
     */
    private String generateSecureToken() {

        byte[] bytes =
                new byte[TOKEN_RANDOM_BYTES];

        secureRandom.nextBytes(bytes);

        return Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    /*
     * Store only SHA-256 hashes of
     * refresh tokens.
     *
     * Raw tokens are returned to the client
     * and are never persisted in plaintext.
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
                    .formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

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
