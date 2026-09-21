package com.shopco.catalog.api.admin;

import com.shopco.catalog.application.AdminProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/products")
public class AdminProductController {

        private final AdminProductService adminProductService;

        public AdminProductController(
                        AdminProductService adminProductService) {
                this.adminProductService = adminProductService;
        }

        @PostMapping
        public ResponseEntity<CreateProductResponse> createProduct(
                        @Valid @RequestBody CreateProductRequest request) {

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(
                                                adminProductService
                                                                .createProduct(request));
        }
}