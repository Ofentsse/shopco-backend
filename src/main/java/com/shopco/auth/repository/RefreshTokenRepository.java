package com.shopco.auth.repository;

import com.shopco.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken>
    findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
        UPDATE RefreshToken r
           SET r.revokedAt = :revokedAt
         WHERE r.familyId = :familyId
           AND r.revokedAt IS NULL
    """)
    int revokeFamily(
            UUID familyId,
            Instant revokedAt
    );
}