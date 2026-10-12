package com.shopco.catalog.api;

import com.shopco.catalog.application.ProductSearchCriteria;
import com.shopco.catalog.application.ProductService;
import com.shopco.shared.validation.PageableValidator;
import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Set;

@RestController
@Validated
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final Set<String>
            ALLOWED_SORT_FIELDS =
            Set.of(
                    "name"
            );

    private final ProductService
            productService;

    public ProductController(
            ProductService productService
    ) {

        this.productService =
                productService;
    }

    /*
     * =========================================================
     * LIST / SEARCH PRODUCTS
     * =========================================================
     */
    @GetMapping
    public Page<ProductSummaryResponse> getProducts(

            @RequestParam(
                    required = false
            )
            @Size(
                    max =
                            ValidationLimits
                                    .PRODUCT_SEARCH_MAX
            )
            String search,

            @RequestParam(
                    required = false
            )
            String category,

            @RequestParam(
                    required = false
            )
            @DecimalMin(
                    value = "0.00",
                    inclusive = true
            )
            BigDecimal minPrice,

            @RequestParam(
                    required = false
            )
            @DecimalMin(
                    value = "0.00",
                    inclusive = true
            )
            BigDecimal maxPrice,

            @RequestParam(
                    required = false
            )
            @Size(
                    max =
                            ValidationLimits
                                    .PRODUCT_COLOUR_MAX
            )
            String colour,

            @RequestParam(
                    required = false
            )
            @Size(
                    max =
                            ValidationLimits
                                    .PRODUCT_SIZE_MAX
            )
            String size,

            @PageableDefault(
                    size = 20,
                    sort = "name"
            )
            Pageable pageable
    ) {

        /*
         * Only explicitly approved entity
         * properties may be used for sorting.
         */
        PageableValidator.validate(
                pageable,
                ALLOWED_SORT_FIELDS
        );

        ProductSearchCriteria criteria =
                new ProductSearchCriteria(
                        search,
                        category,
                        minPrice,
                        maxPrice,
                        colour,
                        size
                );

        return productService.getProducts(
                criteria,
                pageable
        );
    }

    /*
     * =========================================================
     * PRODUCT DETAIL
     * =========================================================
     */
    @GetMapping("/{slug}")
    public ProductDetailResponse getProductBySlug(

            @PathVariable
            @NotBlank
            @Size(
                    max =
                            ValidationLimits
                                    .PRODUCT_SLUG_MAX
            )
            String slug
    ) {

        return productService
                .getProductBySlug(
                        slug.trim()
                );
    }
}