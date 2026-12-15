package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.ProcessedCheckoutEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProcessedCheckoutRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;

/**
 * Applies a paid checkout to the cart in its own short transaction, separate from the Stripe call.
 * Records the Stripe session id first (unique), so each paid session changes the cart at most once.
 * Uses bulk statements scoped by user id, so concurrent confirms never fail on rows already removed.
 */
@Component
public class CartCheckoutWriter {

    private final CartItemRepository cartItemRepository;
    private final ProcessedCheckoutRepository processedCheckoutRepository;
    private final Clock clock;

    public CartCheckoutWriter(CartItemRepository cartItemRepository,
                              ProcessedCheckoutRepository processedCheckoutRepository,
                              Clock clock) {
        this.cartItemRepository = cartItemRepository;
        this.processedCheckoutRepository = processedCheckoutRepository;
        this.clock = clock;
    }

    /**
     * For each paid line still owned by the user: delete it if the paid quantity covers it, otherwise
     * reduce it by the paid quantity. Does nothing if this Stripe session was already applied.
     *
     * @param paidQuantities cart line id to quantity paid
     * @return false if the session had already been applied
     * @throws org.springframework.dao.DataIntegrityViolationException if a concurrent confirm recorded the
     *         same session first (the whole transaction rolls back)
     */
    @Transactional
    public boolean removePaidLines(Long userId, String stripeSessionId, Map<Long, Integer> paidQuantities) {
        if (processedCheckoutRepository.existsByStripeSessionId(stripeSessionId)) {
            return false;
        }
        processedCheckoutRepository.saveAndFlush(new ProcessedCheckoutEntity(stripeSessionId, userId, clock.instant()));
        paidQuantities.forEach((lineId, paidQty) -> {
            // Delete first: reducing first could leave quantity <= paidQty, which the delete would then remove.
            cartItemRepository.deleteOwnedLineIfPaidInFull(lineId, userId, paidQty);
            cartItemRepository.reduceOwnedLineQuantity(lineId, userId, paidQty);
        });
        return true;
    }
}
