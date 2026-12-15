package com.titangym.ecommerce.service;

import java.util.Locale;

/**
 * What Stripe says it charged for a Checkout Session ({@code amount_total} in paise, {@code currency}).
 * Either part may be null when Stripe did not send it; a null part is not checked.
 */
public record StripeCharge(Long amountTotal, String currency) {

    static final String EXPECTED_CURRENCY = "inr";

    /** True unless Stripe's amount or currency contradicts the order built from the pending lines. */
    public boolean matches(long orderTotalPaise) {
        boolean amountOk = amountTotal == null || amountTotal == orderTotalPaise;
        boolean currencyOk = currency == null || EXPECTED_CURRENCY.equals(currency.toLowerCase(Locale.ROOT));
        return amountOk && currencyOk;
    }
}
