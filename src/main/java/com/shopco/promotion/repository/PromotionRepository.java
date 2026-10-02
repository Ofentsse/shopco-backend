package com.shopco.promotion.repository;

import com.shopco.promotion.domain.Promotion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PromotionRepository
        extends JpaRepository<Promotion, UUID> {

    Optional<Promotion> findByCodeIgnoreCase(
            String code
    );

    boolean existsByCodeIgnoreCase(
            String code
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p
            from Promotion p
            where upper(p.code) = upper(:code)
            """)
    Optional<Promotion> findByCodeForUpdate(
            @Param("code")
            String code
    );
}