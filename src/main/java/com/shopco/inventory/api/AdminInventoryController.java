package com.shopco.inventory.api;

import com.shopco.inventory.application.InventoryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/inventory")
public class AdminInventoryController {

    private final InventoryService inventoryService;

    public AdminInventoryController(
            InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PutMapping("/{variantId}")
    public InventoryResponse setStock(
            @PathVariable UUID variantId,

            @Valid @RequestBody SetStockRequest request) {
        return inventoryService
                .setStock(
                        variantId,
                        request);
    }

    @GetMapping("/{variantId}")
    public InventoryResponse getInventory(
            @PathVariable UUID variantId) {
        return inventoryService
                .getInventory(variantId);
    } 
}