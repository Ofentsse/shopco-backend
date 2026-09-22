package com.shopco.inventory.repository;

import com.shopco.inventory.domain.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;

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
}