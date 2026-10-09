package com.shopco.catalog.api.admin;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .CATEGORY_NAME_MAX
        )
        String name,

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .CATEGORY_SLUG_MAX
        )
        String slug,

        @Size(
                max =
                        ValidationLimits
                                .CATEGORY_DESCRIPTION_MAX
        )
        String description

) {
}