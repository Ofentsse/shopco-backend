package com.shopco.inventory.api;

import com.shopco.admin.inventory.application.AuditedStockSetService;
import com.shopco.inventory.application.InventoryService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/inventory")
@PreAuthorize("hasRole('ADMIN')")
public class AdminInventoryController {

    private final InventoryService inventoryService;
    private final AuditedStockSetService auditedStockSetService;

    public AdminInventoryController(
            InventoryService inventoryService,
            AuditedStockSetService auditedStockSetService
    ) {
        this.inventoryService = inventoryService;
        this.auditedStockSetService = auditedStockSetService;
    }

    @PutMapping("/{variantId}")
    public InventoryResponse setStock(
            @PathVariable UUID variantId,
            @Valid @RequestBody SetStockRequest request,
            Authentication authentication,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId,
            @RequestHeader(value = "X-Inventory-Reason", required = false) String reason
    ) {
        return auditedStockSetService.setStock(
                variantId,
                request,
                authentication.getName(),
                requestId,
                reason
        );
    }

    @GetMapping("/{variantId}")
    public InventoryResponse getInventory(@PathVariable UUID variantId) {
        return inventoryService.getInventory(variantId);
    }
}
