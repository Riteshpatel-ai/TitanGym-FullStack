package com.titangym.ecommerce.service;

import com.titangym.ecommerce.exception.BadRequestException;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Product list orders accepted by {@code GET /api/v1/products?sort=}. Every order ends with id for stable paging. */
public enum ProductSort {
    RELEVANCE("relevance", Sort.by(Sort.Order.asc("id"))),
    PRICE_ASC("price_asc", Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"))),
    PRICE_DESC("price_desc", Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"))),
    NEWEST("newest", Sort.by(Sort.Order.desc("id"))),
    /** Ordered inside {@link ProductSpecifications} (average rating, unrated last), not by a column. */
    RATING("rating", Sort.unsorted());

    private final String param;
    private final Sort sort;

    ProductSort(String param, Sort sort) {
        this.param = param;
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }

    /** @throws BadRequestException for anything but the documented values; blank means relevance */
    public static ProductSort fromParam(String value) {
        if (value == null || value.isBlank()) {
            return RELEVANCE;
        }
        return Arrays.stream(values())
                .filter(s -> s.param.equals(value.trim()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("sort must be one of: " + Arrays.stream(values())
                        .map(s -> s.param).collect(Collectors.joining(", ")) + "."));
    }
}
