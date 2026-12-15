package com.titangym.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/stripe/confirm}: the Checkout Session id Stripe put in the success URL.
 */
public record ConfirmCheckoutRequestDTO(
        @NotBlank(message = "Session id is required")
        @Size(max = 255, message = "Session id is too long")
        @Pattern(regexp = "^cs_[A-Za-z0-9_]+$", message = "Invalid checkout session id")
        String sessionId
) {
}
