package com.titangym.ecommerce.service;

import com.stripe.Stripe;
import com.stripe.net.Webhook;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Signs payloads with Stripe's v1 scheme (HMAC-SHA256 of "timestamp.payload") using a fake test secret. */
@ExtendWith(MockitoExtension.class)
class StripeWebhookServiceTest {

    private static final String SECRET = "whsec_test_fake_secret";

    @Mock
    private StripeService stripeService;

    @Mock
    private CheckoutRetentionService checkoutRetention;

    private StripeWebhookService service;

    @BeforeEach
    void setUp() {
        service = new StripeWebhookService(SECRET, stripeService, checkoutRetention);
    }

    private static String event(String type, String paymentStatus) {
        return """
                {"id":"evt_test_1","object":"event","api_version":"%s","type":"%s",
                 "data":{"object":{"id":"cs_test_1","object":"checkout.session","payment_status":"%s",
                   "amount_total":99800,"currency":"inr",
                   "metadata":{"userId":"7","cartItems":"3:1"}}}}
                """.formatted(Stripe.API_VERSION, type, paymentStatus);
    }

    private static String sign(String payload, String secret) throws Exception {
        long timestamp = Webhook.Util.getTimeNow();
        String signature = Webhook.Util.computeHmacSha256(secret, timestamp + "." + payload);
        return "t=" + timestamp + ",v1=" + signature;
    }

    @Test
    void paidCompletedSessionIsFulfilled() throws Exception {
        String payload = event("checkout.session.completed", "paid");

        service.handle(payload, sign(payload, SECRET));

        verify(stripeService).fulfillPaidSession("cs_test_1", Map.of("userId", "7", "cartItems", "3:1"),
                new StripeCharge(99_800L, "inr"));
    }

    @Test
    void asyncPaymentSucceededIsFulfilled() throws Exception {
        String payload = event("checkout.session.async_payment_succeeded", "paid");

        service.handle(payload, sign(payload, SECRET));

        verify(stripeService).fulfillPaidSession(anyString(), any(), any());
    }

    @Test
    void completedButUnpaidSessionIsNotFulfilled() throws Exception {
        String payload = event("checkout.session.completed", "unpaid");

        service.handle(payload, sign(payload, SECRET));

        verify(stripeService, never()).fulfillPaidSession(anyString(), any(), any());
    }

    @Test
    void expiredSessionDiscardsItsPendingCheckout() throws Exception {
        String payload = event("checkout.session.expired", "unpaid");

        service.handle(payload, sign(payload, SECRET));

        verify(checkoutRetention).discardPending("cs_test_1");
        verifyNoInteractions(stripeService);
    }

    @Test
    void otherEventTypesAreIgnored() throws Exception {
        String payload = event("payment_intent.created", "unpaid");

        service.handle(payload, sign(payload, SECRET));

        verifyNoInteractions(stripeService, checkoutRetention);
    }

    @Test
    void wrongSecretIsRejected() throws Exception {
        String payload = event("checkout.session.completed", "paid");

        assertThatThrownBy(() -> service.handle(payload, sign(payload, "whsec_someone_else")))
                .isInstanceOf(BadRequestException.class).hasMessage("Invalid signature.");
        verifyNoInteractions(stripeService);
    }

    @Test
    void tamperedPayloadIsRejected() throws Exception {
        String payload = event("checkout.session.completed", "paid");
        String header = sign(payload, SECRET);

        assertThatThrownBy(() -> service.handle(payload.replace("cs_test_1", "cs_test_2"), header))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(stripeService);
    }

    @Test
    void missingSignatureOrJunkBodyIsRejected() {
        assertThatThrownBy(() -> service.handle(event("checkout.session.completed", "paid"), null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.handle("not json", "t=1,v1=abc"))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(stripeService);
    }

    @Test
    void withoutASecretTheEndpointIsUnavailable() {
        StripeWebhookService unconfigured = new StripeWebhookService("", stripeService, checkoutRetention);

        assertThatThrownBy(() -> unconfigured.handle("{}", "t=1,v1=abc"))
                .isInstanceOf(ServiceUnavailableException.class);
        verifyNoInteractions(stripeService);
    }
}
