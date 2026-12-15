package com.titangym.ecommerce.controller;

import com.stripe.exception.StripeException;
import com.titangym.ecommerce.dto.CheckoutRequestDTO;
import com.titangym.ecommerce.dto.ConfirmCheckoutRequestDTO;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.StripeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Checkout endpoints. Both require an authenticated user; the Stripe webhook lives in StripeWebhookController (see SecurityConfig: anyRequest().authenticated()).
 * Stripe failures are mapped to 502 by GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/v1/stripe")
public class StripeController {

    private final StripeService stripeService;

    public StripeController(StripeService stripeService) {
        this.stripeService = stripeService;
    }

    @PostMapping("/create-checkout-session")
    public ResponseEntity<Map<String, String>> createCheckoutSession(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CheckoutRequestDTO request) throws StripeException {
        String url = stripeService.createCheckoutSession(userPrincipal.getUser().getId(), request);
        return ResponseEntity.ok(Map.of("url", url));
    }

    @PostMapping("/confirm")
    public ResponseEntity<Map<String, Object>> confirm(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ConfirmCheckoutRequestDTO request) throws StripeException {
        Long orderId = stripeService.confirmCheckout(userPrincipal.getUser().getId(), request.sessionId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "paid");
        body.put("orderId", orderId);
        return ResponseEntity.ok(body);
    }
}
