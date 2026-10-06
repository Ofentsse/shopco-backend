package com.shopco.admin.dashboard.repository;

import com.shopco.catalog.domain.Product;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.UUID;

public interface AdminDashboardProductRepository
        extends Repository<Product, UUID> {

    @Query("""
            select count(p.id)
            from Product p
            """)
    long countAllProducts();

    @Query("""
            select count(p.id)
            from Product p
            where p.active = true
            """)
    long countActiveProducts();
}