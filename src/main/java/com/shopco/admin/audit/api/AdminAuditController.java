package com.shopco.admin.audit.api;

import com.shopco.admin.audit.application.AdminAuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(
        "/api/v1/admin/audit-events"
)
@PreAuthorize(
        "hasRole('ADMIN')"
)
public class AdminAuditController {

    private final AdminAuditService
            auditService;

    public AdminAuditController(
            AdminAuditService auditService
    ) {

        this.auditService =
                auditService;
    }

    @GetMapping
    public Page<AdminAuditEventResponse> findAll(
            @RequestParam(
                    required = false
            )
            String actorEmail,

            @RequestParam(
                    required = false
            )
            String resourceType,

            Pageable pageable
    ) {

        return auditService.findAll(
                actorEmail,
                resourceType,
                pageable
        );
    }
}