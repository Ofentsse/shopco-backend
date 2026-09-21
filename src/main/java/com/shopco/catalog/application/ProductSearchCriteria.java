package com.shopco.catalog.application;

import java.math.BigDecimal;

public record ProductSearchCriteria(

        String search,
        String category,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        String colour,
        String size

) {
}