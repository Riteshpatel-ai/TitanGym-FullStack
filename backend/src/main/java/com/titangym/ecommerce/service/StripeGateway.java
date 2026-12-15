package com.titangym.ecommerce.service;

import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;

/**
 * Thin seam over the Stripe SDK's static Checkout Session calls so services can be unit tested.
 */
public interface StripeGateway {

    Session createSession(SessionCreateParams params) throws StripeException;

    Session retrieveSession(String sessionId) throws StripeException;
}
