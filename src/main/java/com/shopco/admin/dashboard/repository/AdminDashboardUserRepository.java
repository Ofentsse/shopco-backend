package com.shopco.admin.dashboard.repository;

import com.shopco.user.domain.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.UUID;

public interface AdminDashboardUserRepository
        extends Repository<User, UUID> {

    @Query(
            value = """
                    SELECT COUNT(*)
                    FROM users
                    """,
            nativeQuery = true
    )
    long countAllUsers();
}