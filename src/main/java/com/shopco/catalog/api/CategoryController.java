package com.shopco.catalog.api;

import com.shopco.catalog.application.CategoryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

        private final CategoryService categoryService;

        public CategoryController(
                        CategoryService categoryService) {
                this.categoryService = categoryService;
        }

        @GetMapping
        public List<CategoryResponse> getCategories() {

                return categoryService
                                .getCategories();
        }
}