package com.shopco.promotion.repository;

import com.shopco.promotion.domain.Promotion;
import org.springframework.data.jpa.repository.JpaRepository;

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
}