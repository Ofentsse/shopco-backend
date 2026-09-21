package com.shopco.catalog.api.admin;

import com.shopco.catalog.api.CategoryResponse;
import com.shopco.catalog.application.AdminCategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/categories")
public class AdminCategoryController {

        private final AdminCategoryService adminCategoryService;

        public AdminCategoryController(
                        AdminCategoryService adminCategoryService) {
                this.adminCategoryService = adminCategoryService;
        }

        @PostMapping
        public ResponseEntity<CategoryResponse> createCategory(
                        @Valid @RequestBody CreateCategoryRequest request) {

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(
                                                adminCategoryService
                                                                .createCategory(request));
        }
}