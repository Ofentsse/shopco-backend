package com.shopco.admin.audit.repository;

import com.shopco.admin.audit.domain.AdminAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AdminAuditEventRepository
        extends JpaRepository<AdminAuditEvent, UUID> {

    Page<AdminAuditEvent>
    findAllByActorEmailIgnoreCase(
            String actorEmail,
            Pageable pageable
    );

    Page<AdminAuditEvent>
    findAllByResourceTypeIgnoreCase(
            String resourceType,
            Pageable pageable
    );
}