package com.shopco.inventory.repository;

import com.shopco.inventory.domain.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface InventoryRepository
        extends JpaRepository<Inventory, UUID> {

    Optional<Inventory> findByVariantId(
            UUID variantId
    );

    boolean existsByVariantId(
            UUID variantId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i
        FROM Inventory i
        WHERE i.variant.id = :variantId
    """)
    Optional<Inventory> findByVariantIdForUpdate(
            @Param("variantId")
            UUID variantId
    );
}