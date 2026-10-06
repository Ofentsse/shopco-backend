package com.shopco.admin.inventory.api;

import com.shopco.admin.inventory.application.AdminInventoryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/operations/inventory")
@PreAuthorize("hasRole('ADMIN')")
public class AdminInventoryOperationsController {

    private final AdminInventoryService inventoryService;

    public AdminInventoryOperationsController(
            AdminInventoryService inventoryService
    ) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public Page<AdminInventoryResponse> findAll(
            Pageable pageable
    ) {
        return inventoryService.findAll(pageable);
    }

    @GetMapping("/low-stock")
    public Page<AdminInventoryResponse> findLowStock(
            Pageable pageable
    ) {
        return inventoryService.findLowStock(pageable);
    }

    @GetMapping("/{variantId}")
    public AdminInventoryResponse findByVariantId(
            @PathVariable UUID variantId
    ) {
        return inventoryService.findByVariantId(variantId);
    }

    @PostMapping("/{variantId}/adjust")
    public AdminInventoryResponse adjust(
            @PathVariable UUID variantId,
            @Valid @RequestBody InventoryAdjustmentRequest request,
            Authentication authentication,
            @RequestHeader(
                    value = "X-Request-ID",
                    required = false
            ) String requestId
    ) {
        return inventoryService.adjust(
                variantId,
                request,
                authentication.getName(),
                requestId
        );
    }
}