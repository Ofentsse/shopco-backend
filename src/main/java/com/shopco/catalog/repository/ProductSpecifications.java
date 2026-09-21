package com.shopco.catalog.repository;

import com.shopco.catalog.application.ProductSearchCriteria;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> matches(
            ProductSearchCriteria criteria) {
        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            /*
             * Public catalogue only returns
             * active products.
             */
            predicates.add(
                    cb.isTrue(
                            root.get("active")));

            /*
             * Search:
             * name, slug or description.
             */
            if (hasText(criteria.search())) {

                String search = "%" +
                        criteria.search()
                                .trim()
                                .toLowerCase(Locale.ROOT)
                        + "%";

                Predicate nameMatch = cb.like(
                        cb.lower(
                                root.get("name")),
                        search);

                Predicate slugMatch = cb.like(
                        cb.lower(
                                root.get("slug")),
                        search);

                Predicate descriptionMatch = cb.like(
                        cb.lower(
                                root.get("description")),
                        search);

                predicates.add(
                        cb.or(
                                nameMatch,
                                slugMatch,
                                descriptionMatch));
            }

            /*
             * Category filter.
             */
            if (hasText(criteria.category())) {

                Join<Product, Category> categoryJoin = root.join(
                        "categories",
                        JoinType.INNER);

                predicates.add(
                        cb.equal(
                                cb.lower(
                                        categoryJoin.get("slug")),
                                criteria.category()
                                        .trim()
                                        .toLowerCase(
                                                Locale.ROOT)));

                predicates.add(
                        cb.isTrue(
                                categoryJoin.get("active")));
            }

            /*
             * Price range currently uses
             * the product base price.
             */
            if (criteria.minPrice() != null) {

                predicates.add(
                        cb.greaterThanOrEqualTo(
                                root.get("basePrice"),
                                criteria.minPrice()));
            }

            if (criteria.maxPrice() != null) {

                predicates.add(
                        cb.lessThanOrEqualTo(
                                root.get("basePrice"),
                                criteria.maxPrice()));
            }

            /*
             * Colour and size must belong to
             * the SAME active variant.
             *
             * Therefore only one variants join
             * is created for both filters.
             */
            if (hasText(criteria.colour())
                    || hasText(criteria.size())) {

                Join<Product, ProductVariant> variantJoin = root.join(
                        "variants",
                        JoinType.INNER);

                predicates.add(
                        cb.isTrue(
                                variantJoin.get("active")));

                if (hasText(criteria.colour())) {

                    predicates.add(
                            cb.equal(
                                    cb.lower(
                                            variantJoin.get(
                                                    "colour")),
                                    criteria.colour()
                                            .trim()
                                            .toLowerCase(
                                                    Locale.ROOT)));
                }

                if (hasText(criteria.size())) {

                    predicates.add(
                            cb.equal(
                                    cb.lower(
                                            variantJoin.get(
                                                    "size")),
                                    criteria.size()
                                            .trim()
                                            .toLowerCase(
                                                    Locale.ROOT)));
                }
            }

            /*
             * Joining categories/variants may
             * otherwise create duplicate products.
             */
            query.distinct(true);

            return cb.and(
                    predicates.toArray(
                            new Predicate[0]));
        };
    }

    private static boolean hasText(
            String value) {
        return value != null
                && !value.trim().isEmpty();
    }
}