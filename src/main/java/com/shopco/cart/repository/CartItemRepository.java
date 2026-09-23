package com.shopco.cart.repository;

import com.shopco.cart.domain.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository
        extends JpaRepository<CartItem, UUID> {

    Optional<CartItem> findByCartIdAndVariantId(
            UUID cartId,
            UUID variantId
    );

    Optional<CartItem> findByIdAndCartId(
            UUID itemId,
            UUID cartId
    );
}