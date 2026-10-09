package com.shopco.auth.repository;

import com.shopco.auth.domain.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    /*
     * =========================================================
     * NORMAL LOOKUP
     * =========================================================
     *
     * Used for operations that do not need to
     * serialize refresh-token rotation.
     */
    Optional<RefreshToken> findByTokenHash(
            String tokenHash
    );

    /*
     * =========================================================
     * ROTATION LOOKUP
     * =========================================================
     *
     * A refresh token is effectively a single-use
     * credential.
     *
     * Concurrent requests attempting to rotate the
     * same token must therefore serialize on the
     * database row.
     *
     * Transaction A:
     *
     * SELECT ... FOR UPDATE
     * rotate token
     * revoke original
     * COMMIT
     *
     * Transaction B:
     *
     * waits for A
     * reads original again
     * sees revokedAt != null
     * detects reuse
     * revokes token family
     * fails
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
          FROM RefreshToken r
         WHERE r.tokenHash = :tokenHash
    """)
    Optional<RefreshToken> findByTokenHashForUpdate(
            @Param("tokenHash")
            String tokenHash
    );

    /*
     * =========================================================
     * TOKEN FAMILY REVOCATION
     * =========================================================
     *
     * Reuse of any revoked token invalidates every
     * still-active token in the same rotation family.
     */
    @Modifying
    @Query("""
        UPDATE RefreshToken r
           SET r.revokedAt = :revokedAt
         WHERE r.familyId = :familyId
           AND r.revokedAt IS NULL
    """)
    int revokeFamily(
            @Param("familyId")
            UUID familyId,

            @Param("revokedAt")
            Instant revokedAt
    );
}