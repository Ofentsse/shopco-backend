package com.shopco.admin.dashboard.repository;

import com.shopco.catalog.domain.Product;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.UUID;

public interface AdminDashboardProductRepository
        extends Repository<Product, UUID> {

    @Query(
            value = """
                    SELECT COUNT(*)
                    FROM products
                    """,
            nativeQuery = true
    )
    long countAllProducts();

    @Query(
            value = """
                    SELECT COUNT(*)
                    FROM products
                    WHERE active = TRUE
                    """,
            nativeQuery = true
    )
    long countActiveProducts();
}