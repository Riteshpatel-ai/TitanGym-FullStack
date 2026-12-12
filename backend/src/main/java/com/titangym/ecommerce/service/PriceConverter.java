package com.titangym.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converts stored product prices to INR for display, the same way the catalog does.
 */
public final class PriceConverter {

    // Fixed exchange rate: 1 USD = 83 INR
    private static final BigDecimal USD_TO_INR = BigDecimal.valueOf(83);

    private PriceConverter() {
    }

    public static BigDecimal toINR(BigDecimal amount) {
        if (amount == null) return null;
        return amount.multiply(USD_TO_INR).setScale(2, RoundingMode.HALF_UP);
    }
}
