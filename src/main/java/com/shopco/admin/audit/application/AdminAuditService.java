package com.shopco.admin.audit.application;

import com.shopco.admin.audit.api.AdminAuditEventResponse;
import com.shopco.admin.audit.domain.AdminAuditEvent;
import com.shopco.admin.audit.repository.AdminAuditEventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuditService {

    private final AdminAuditEventRepository
            auditRepository;

    public AdminAuditService(
            AdminAuditEventRepository auditRepository
    ) {

        this.auditRepository =
                auditRepository;
    }

    /*
     * Runs in its own transaction so an audit record
     * can be persisted independently of the calling
     * admin operation.
     */
    @Transactional(
            propagation = Propagation.REQUIRES_NEW
    )
    public void record(
            String actorEmail,
            String action,
            String resourceType,
            String resourceId,
            String details,
            String requestId
    ) {

        AdminAuditEvent event =
                new AdminAuditEvent(
                        actorEmail,
                        action,
                        resourceType,
                        resourceId,
                        details,
                        requestId
                );

        auditRepository.save(
                event
        );
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditEventResponse> findAll(
            String actorEmail,
            String resourceType,
            Pageable pageable
    ) {

        if (actorEmail != null
                && !actorEmail.isBlank()) {

            return auditRepository
                    .findAllByActorEmailIgnoreCase(
                            actorEmail.trim(),
                            pageable
                    )
                    .map(
                            this::toResponse
                    );
        }

        if (resourceType != null
                && !resourceType.isBlank()) {

            return auditRepository
                    .findAllByResourceTypeIgnoreCase(
                            resourceType.trim(),
                            pageable
                    )
                    .map(
                            this::toResponse
                    );
        }

        return auditRepository
                .findAll(
                        pageable
                )
                .map(
                        this::toResponse
                );
    }

    private AdminAuditEventResponse toResponse(
            AdminAuditEvent event
    ) {

        return new AdminAuditEventResponse(
                event.getId(),
                event.getActorEmail(),
                event.getAction(),
                event.getResourceType(),
                event.getResourceId(),
                event.getDetails(),
                event.getRequestId(),
                event.getCreatedAt()
        );
    }
}