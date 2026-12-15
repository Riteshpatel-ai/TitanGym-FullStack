package com.titangym.ecommerce.service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Production {@link StripeGateway} that calls the Stripe API.
 */
@Component
public class StripeSdkGateway implements StripeGateway {

    private final String stripeApiKey;

    public StripeSdkGateway(@Value("${stripe.secret.key}") String stripeApiKey) {
        this.stripeApiKey = stripeApiKey;
    }

    @PostConstruct
    void init() {
        Stripe.apiKey = stripeApiKey;
    }

    @Override
    public Session createSession(SessionCreateParams params) throws StripeException {
        return Session.create(params);
    }

    @Override
    public Session retrieveSession(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }
}
