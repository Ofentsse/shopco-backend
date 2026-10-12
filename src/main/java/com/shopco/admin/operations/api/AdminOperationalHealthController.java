package com.shopco.admin.operations.api;

import com.shopco.admin.operations.application.AdminOperationalHealthService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(
        "/api/v1/admin/operations"
)
@PreAuthorize(
        "hasRole('ADMIN')"
)
public class AdminOperationalHealthController {

    private final AdminOperationalHealthService
            healthService;

    public AdminOperationalHealthController(
            AdminOperationalHealthService healthService
    ) {

        this.healthService =
                healthService;
    }

    @GetMapping("/health")
    public AdminOperationalHealthResponse health() {

        return healthService
                .getHealth();
    }

    @GetMapping("/stale-orders")
    public List<StaleOrderResponse> staleOrders() {

        return healthService
                .findStaleOrders();
    }
}