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
            RefreshTokenRepository
                    refreshTokenRepository,

            @Value(
                "${security.refresh-token.days}"
            )
            long refreshTokenDays
    ) {
        this.refreshTokenRepository =
                refreshTokenRepository;

        this.refreshTokenDays =
                refreshTokenDays;
    }

    @Transactional
    public IssuedRefreshToken issue(
            User user
    ) {

        UUID familyId = UUID.randomUUID();

        return createToken(
                user,
                familyId
        );
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public IssuedRefreshToken rotate(
            String rawToken
    ) {

        String currentHash =
                hash(rawToken);

        RefreshToken existing =
                refreshTokenRepository
                        .findByTokenHash(
                                currentHash
                        )
                        .orElseThrow(
                                InvalidRefreshTokenException::new
                        );

        /*
         * Reuse detection:
         * a previously revoked token has been
         * presented again.
         */
        if (existing.isRevoked()) {

            refreshTokenRepository
                    .revokeFamily(
                            existing.getFamilyId(),
                            Instant.now()
                    );

            throw new InvalidRefreshTokenException();
        }

        if (existing.isExpired()) {

            existing.revoke();

            throw new InvalidRefreshTokenException();
        }

        IssuedRefreshToken replacement =
                createToken(
                        existing.getUser(),
                        existing.getFamilyId()
                );

        existing.revoke(
                hash(replacement.rawToken())
        );

        return replacement;
    }

    @Transactional
    public void revokeFamily(
            String rawToken
    ) {

        String tokenHash =
                hash(rawToken);

        refreshTokenRepository
                .findByTokenHash(tokenHash)
                .ifPresent(token ->
                        refreshTokenRepository
                                .revokeFamily(
                                        token.getFamilyId(),
                                        Instant.now()
                                )
                );
    }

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

    private String generateSecureToken() {

        byte[] bytes = new byte[32];

        secureRandom.nextBytes(bytes);

        return Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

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