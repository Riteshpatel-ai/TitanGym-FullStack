package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.repository.OrderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * The one place a paid Stripe Checkout Session becomes an order, used by both {@code POST /stripe/confirm} and the
 * Stripe webhook. Idempotent by Stripe session id: whichever call comes first creates the order, the others get
 * the same order id. Callers must have checked that the session is paid.
 */
@Service
public class OrderFulfillmentService {

    private final OrderWriter orderWriter;
    private final OrderRepository orderRepository;

    public OrderFulfillmentService(OrderWriter orderWriter, OrderRepository orderRepository) {
        this.orderWriter = orderWriter;
        this.orderRepository = orderRepository;
    }

    /**
     * @param charge Stripe's amount_total and currency for the session, or null when not available
     * @return the order id; empty when the session has no pending checkout (started before orders existed)
     */
    public Optional<Long> fulfill(String stripeSessionId, StripeCharge charge) {
        try {
            return orderWriter.createOrder(stripeSessionId, charge);
        } catch (DataIntegrityViolationException e) {
            // A concurrent confirm or webhook inserted this session's order first and has committed it.
            return Optional.of(orderRepository.findByStripeSessionId(stripeSessionId)
                    .map(OrderEntity::getId)
                    .orElseThrow(() -> e));
        }
    }
}
