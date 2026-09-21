package com.shopco.catalog.api;

import com.shopco.catalog.application.ProductSearchCriteria;
import com.shopco.catalog.application.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

        private final ProductService productService;

        public ProductController(
                        ProductService productService) {
                this.productService = productService;
        }

        @GetMapping
        public Page<ProductSummaryResponse> getProducts(

                        @RequestParam(required = false) String search,

                        @RequestParam(required = false) String category,

                        @RequestParam(required = false) BigDecimal minPrice,

                        @RequestParam(required = false) BigDecimal maxPrice,

                        @RequestParam(required = false) String colour,

                        @RequestParam(required = false) String size,

                        @PageableDefault(size = 20, sort = "name") Pageable pageable) {

                ProductSearchCriteria criteria = new ProductSearchCriteria(
                                search,
                                category,
                                minPrice,
                                maxPrice,
                                colour,
                                size);

                return productService
                                .getProducts(
                                                criteria,
                                                pageable);
        }

        @GetMapping("/{slug}")
        public ProductDetailResponse getProductBySlug(
                        @PathVariable String slug) {

                return productService
                                .getProductBySlug(slug);
        }
}