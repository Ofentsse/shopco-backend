package com.shopco.shared.validation;

import com.shopco.shared.exception.InvalidPaginationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class PageableValidator {

    private PageableValidator() {
    }

    public static void validate(
            Pageable pageable,
            Set<String> allowedSortProperties
    ) {

        if (pageable == null) {

            throw new InvalidPaginationException(
                    "Pagination information is required."
            );
        }

        if (pageable.getPageNumber() < 0) {

            throw new InvalidPaginationException(
                    "Page number must not be negative."
            );
        }

        if (pageable.getPageSize() < 1
                || pageable.getPageSize()
                > ValidationLimits.PAGE_SIZE_MAX) {

            throw new InvalidPaginationException(
                    "Page size must be between 1 and "
                            + ValidationLimits.PAGE_SIZE_MAX
                            + "."
            );
        }

        for (Sort.Order sortOrder
                : pageable.getSort()) {

            String property =
                    sortOrder.getProperty();

            if (!allowedSortProperties.contains(
                    property
            )) {

                throw new InvalidPaginationException(
                        "Unsupported sort property: "
                                + property
                );
            }
        }
    }
}