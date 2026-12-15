package com.titangym.ecommerce.service;

import com.titangym.ecommerce.exception.BadRequestException;

import java.math.BigDecimal;

/**
 * Validated product list filters. Prices are rupees, compared with {@code products.price}.
 *
 * @param search   free text matched against name, description and category; null for none
 * @param category exact category (case-insensitive); null for any
 */
public record ProductFilter(String search, String category, BigDecimal minPrice, BigDecimal maxPrice, ProductSort sort) {

    private static final int MAX_TEXT = 100;

    /** @throws BadRequestException when a value is out of range */
    public static ProductFilter of(String search, String category, BigDecimal minPrice, BigDecimal maxPrice, String sort) {
        if (minPrice != null && minPrice.signum() < 0) {
            throw new BadRequestException("minPrice must be 0 or more.");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new BadRequestException("maxPrice must be 0 or more.");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice must not be more than maxPrice.");
        }
        return new ProductFilter(text(search, "search"), text(category, "category"), minPrice, maxPrice,
                ProductSort.fromParam(sort));
    }

    private static String text(String value, String name) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.length() > MAX_TEXT) {
            throw new BadRequestException(name + " must be at most " + MAX_TEXT + " characters.");
        }
        return value.trim();
    }
}
