package com.titangym.ecommerce.service;

import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import com.titangym.ecommerce.dto.CheckoutRequestDTO;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.ConflictException;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.PendingCheckoutEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.PendingCheckoutRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.InvalidRequestException;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StripeServiceTest {

    private static final long USER_ID = 7L;
    private static final long OTHER_USER_ID = 99L;

    @Mock
    private StripeGateway stripeGateway;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private CartCheckoutWriter cartCheckoutWriter;

    @Mock
    private PendingCheckoutRepository pendingCheckoutRepository;

    @Mock
    private OrderFulfillmentService orderFulfillmentService;

    private StripeService service;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        service = new StripeService(stripeGateway, cartItemRepository, cartCheckoutWriter, pendingCheckoutRepository,
                orderFulfillmentService, Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC),
                "http://shop.test/");
        user = new UserEntity(USER_ID, "testuser", "hashed", "test.user@example.com");
    }

    private static CheckoutRequestDTO validRequest() {
        return new CheckoutRequestDTO("Test Buyer", "buyer@example.com", "+91 98765-43210",
                "1 Test Street", "Testcity", "Teststate", "400001");
    }

    private CartItemEntity line(long id, String name, String price, int stock, int qty) {
        ProductEntity product = new ProductEntity(id * 10, name, "desc", new BigDecimal(price),
                "/img.jpg", "equipment", stock);
        return new CartItemEntity(id, user, product, qty);
    }

    private SessionCreateParams createAndCapture() throws Exception {
        Session session = new Session();
        session.setUrl("https://checkout.stripe.test/pay/cs_test_1");
        when(stripeGateway.createSession(any())).thenReturn(session);

        String url = service.createCheckoutSession(USER_ID, validRequest());

        assertThat(url).isEqualTo("https://checkout.stripe.test/pay/cs_test_1");
        ArgumentCaptor<SessionCreateParams> captor = ArgumentCaptor.forClass(SessionCreateParams.class);
        verify(stripeGateway).createSession(captor.capture());
        return captor.getValue();
    }

    @Test
    void unitAmountAndNameComeFromDatabaseProduct() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Yoga Mat, 6 mm", "899", 25, 2)));

        SessionCreateParams params = createAndCapture();

        SessionCreateParams.LineItem item = params.getLineItems().get(0);
        assertThat(item.getPriceData().getUnitAmount()).isEqualTo(89_900L);
        assertThat(item.getPriceData().getCurrency()).isEqualTo("inr");
        assertThat(item.getPriceData().getProductData().getName()).isEqualTo("Yoga Mat, 6 mm");
        assertThat(item.getQuantity()).isEqualTo(2L);
    }

    @Test
    void convertsFractionalRupeesToPaise() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Treadmill", "54999.50", 5, 1)));

        SessionCreateParams params = createAndCapture();

        assertThat(params.getLineItems().get(0).getPriceData().getUnitAmount()).isEqualTo(5_499_950L);
    }

    @Test
    void buildsRedirectUrlsFromConfigAndSetsMetadataAndShipping() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(3, "Gloves", "499", 50, 1),
                line(5, "Shaker", "349", 80, 3)));

        SessionCreateParams params = createAndCapture();

        assertThat(params.getSuccessUrl()).isEqualTo("http://shop.test/success?session_id={CHECKOUT_SESSION_ID}");
        assertThat(params.getCancelUrl()).isEqualTo("http://shop.test/cancel");
        assertThat(params.getMetadata()).containsEntry("userId", "7").containsEntry("cartItems", "3:1,5:3");
        assertThat(params.getCustomerEmail()).isEqualTo("buyer@example.com");
        SessionCreateParams.PaymentIntentData.Shipping shipping = params.getPaymentIntentData().getShipping();
        assertThat(shipping.getName()).isEqualTo("Test Buyer");
        assertThat(shipping.getPhone()).isEqualTo("+919876543210");
        assertThat(shipping.getAddress().getPostalCode()).isEqualTo("400001");
        assertThat(shipping.getAddress().getCountry()).isEqualTo("IN");
        assertThat(params.getLineItems()).hasSize(2);
    }

    @Test
    void sessionExpiresAfter31Minutes() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(line(1, "Gloves", "499", 50, 1)));
        long before = Instant.now().getEpochSecond();

        SessionCreateParams params = createAndCapture();

        assertThat(params.getExpiresAt()).isBetween(before + 31 * 60, Instant.now().getEpochSecond() + 31 * 60);
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "-5, 1", "499, 0"})
    void unbuyableLineIsRejected(String price, int qty) throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(line(1, "Gloves", price, 50, qty)));

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Gloves can't be bought right now. Remove it from your cart.");
        verify(stripeGateway, never()).createSession(any());
    }

    @Test
    void lineWithoutPriceIsRejected() throws Exception {
        CartItemEntity noPrice = line(1, "Gloves", "499", 50, 1);
        noPrice.getProduct().setPrice(null);
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(noPrice));

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Gloves can't be bought right now. Remove it from your cart.");
    }

    @Test
    void cartWithMoreThan40LinesIsRejected() throws Exception {
        List<CartItemEntity> lines = new ArrayList<>();
        for (long i = 1; i <= 41; i++) {
            lines.add(line(i, "Item " + i, "100", 50, 1));
        }
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(lines);

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Your cart has too many different items. Check out up to 40 at a time.");
    }

    @Test
    void cartWith40LinesFitsInStripeMetadata() throws Exception {
        List<CartItemEntity> lines = new ArrayList<>();
        for (long i = 1; i <= 40; i++) {
            lines.add(line(1_000_000L + i, "Item " + i, "100", 999, 99));
        }
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(lines);

        SessionCreateParams params = createAndCapture();

        assertThat(params.getMetadata().get("cartItems")).hasSizeLessThanOrEqualTo(500);
    }

    @Test
    void metadataOverStripeLimitIsRejected() throws Exception {
        List<CartItemEntity> lines = new ArrayList<>();
        for (long i = 1; i <= 40; i++) {
            lines.add(line(1_000_000_000_000L + i, "Item " + i, "100", 99_999, 99_999));
        }
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(lines);

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Your cart has too many different items. Check out up to 40 at a time.");
    }

    @Test
    void emptyCartIsRejected() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Your cart is empty.");
        verify(stripeGateway, never()).createSession(any());
    }

    @Test
    void stockShortfallIsAConflictAndCreatesNoSession() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Creatine Monohydrate, 250 g", "999", 3, 5)));

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only 3 left of Creatine Monohydrate, 250 g. Update your cart.");
        verify(stripeGateway, never()).createSession(any());
        verifyNoInteractions(pendingCheckoutRepository);
    }

    @Test
    void soldOutProductIsAConflictAndCreatesNoSession() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Creatine Monohydrate, 250 g", "999", 0, 3)));

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Creatine Monohydrate, 250 g is sold out. Remove it from your cart.");
        verify(stripeGateway, never()).createSession(any());
    }

    @Test
    void shortfallOnALaterLineStillCreatesNoSession() throws Exception {
        // FR-009 repro: 3 creatine in stock were bought, stock is now 0, the same 3 are still in a cart.
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Gloves", "499", 50, 1),
                line(2, "Creatine Monohydrate, 250 g", "999", 0, 3)));

        assertThatThrownBy(() -> service.createCheckoutSession(USER_ID, validRequest()))
                .isInstanceOf(ConflictException.class);
        verify(stripeGateway, never()).createSession(any());
    }

    @Test
    void quantityEqualToStockIsAllowed() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(1, "Creatine Monohydrate, 250 g", "999", 3, 3)));

        assertThat(createAndCapture().getLineItems().get(0).getQuantity()).isEqualTo(3L);
    }

    private static Session session(String userId, String paymentStatus, String cartItems) {
        Session session = new Session();
        session.setPaymentStatus(paymentStatus);
        session.setMetadata(Map.of("userId", userId, "cartItems", cartItems));
        return session;
    }

    @Test
    void confirmRejectsAnotherUsersSession() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session(String.valueOf(OTHER_USER_ID), "paid", "1:1"));

        assertThatThrownBy(() -> service.confirmCheckout(USER_ID, "cs_test_1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Checkout session not found.");
        verifyNoInteractions(cartCheckoutWriter);
    }

    @Test
    void confirmRejectsSessionWithoutMetadata() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(new Session());

        assertThatThrownBy(() -> service.confirmCheckout(USER_ID, "cs_test_1"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void confirmMapsUnknownSessionIdToNotFound() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_unknown"))
                .thenThrow(new InvalidRequestException("No such checkout.session", "id", "req_1", null, 404, null));

        assertThatThrownBy(() -> service.confirmCheckout(USER_ID, "cs_test_unknown"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Checkout session not found.");
    }

    @Test
    void confirmLetsOtherStripeFailuresPropagate() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenThrow(new ApiConnectionException("network down"));

        assertThatThrownBy(() -> service.confirmCheckout(USER_ID, "cs_test_1"))
                .isInstanceOf(ApiConnectionException.class);
    }

    @Test
    void confirmRejectsUnpaidSession() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session("7", "unpaid", "1:1"));

        assertThatThrownBy(() -> service.confirmCheckout(USER_ID, "cs_test_1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Payment isn't complete yet.");
        verifyNoInteractions(cartCheckoutWriter);
    }

    @Test
    void confirmPassesPaidQuantitiesToWriterForCaller() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session("7", "paid", "3:1,5:3"));

        service.confirmCheckout(USER_ID, "cs_test_1");

        verify(cartCheckoutWriter).removePaidLines(USER_ID, "cs_test_1", Map.of(3L, 1, 5L, 3));
    }

    @Test
    void secondConfirmAfterLinesAreGoneDoesNotFail() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session("7", "paid", "3:1"));

        service.confirmCheckout(USER_ID, "cs_test_1");
        service.confirmCheckout(USER_ID, "cs_test_1");

        // Each confirm passes the Stripe session id; the writer skips one it has already recorded.
        verify(cartCheckoutWriter, times(2)).removePaidLines(USER_ID, "cs_test_1", Map.of(3L, 1));
    }

    @Test
    void concurrentConfirmThatLosesTheUniqueInsertIsStillPaid() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session("7", "paid", "3:1"));
        when(cartCheckoutWriter.removePaidLines(USER_ID, "cs_test_1", Map.of(3L, 1)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatCode(() -> service.confirmCheckout(USER_ID, "cs_test_1")).doesNotThrowAnyException();
    }

    @Test
    void confirmDoesNotHoldADatabaseTransactionWhileCallingStripe() throws Exception {
        Method confirm = StripeService.class.getMethod("confirmCheckout", Long.class, String.class);

        assertThat(confirm.isAnnotationPresent(Transactional.class)).isFalse();
        assertThat(StripeService.class.isAnnotationPresent(Transactional.class)).isFalse();
    }

    @Test
    void createRecordsWhatTheSessionChargesBeforeReturningTheUrl() throws Exception {
        when(cartItemRepository.findByUserId(USER_ID)).thenReturn(List.of(
                line(3, "Gloves", "499", 50, 2),
                line(5, "Treadmill", "54999.50", 5, 1)));
        Session session = new Session();
        session.setId("cs_test_9");
        session.setUrl("https://checkout.stripe.test/pay/cs_test_9");
        when(stripeGateway.createSession(any())).thenReturn(session);

        service.createCheckoutSession(USER_ID, validRequest());

        ArgumentCaptor<PendingCheckoutEntity> saved = ArgumentCaptor.forClass(PendingCheckoutEntity.class);
        verify(pendingCheckoutRepository).save(saved.capture());
        PendingCheckoutEntity pending = saved.getValue();
        assertThat(pending.getStripeSessionId()).isEqualTo("cs_test_9");
        assertThat(pending.getUserId()).isEqualTo(USER_ID);
        assertThat(PendingLine.fromJson(pending.getItemsJson())).containsExactly(
                new PendingLine(3L, 30L, "Gloves", 49_900L, 2, "/img.jpg"),
                new PendingLine(5L, 50L, "Treadmill", 5_499_950L, 1, "/img.jpg"));
        assertThat(pending.getShipping().getPhone()).isEqualTo("+919876543210");
        assertThat(pending.getShipping().getPostal()).isEqualTo("400001");
        assertThat(pending.getShipping().toString()).doesNotContain("Test Buyer");
    }

    @Test
    void confirmReturnsTheOrderAndSkipsTheOldCartPath() throws Exception {
        Session paid = session("7", "paid", "3:1");
        paid.setAmountTotal(49_900L);
        paid.setCurrency("inr");
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(paid);
        when(orderFulfillmentService.fulfill("cs_test_1", new StripeCharge(49_900L, "inr")))
                .thenReturn(java.util.Optional.of(42L));

        assertThat(service.confirmCheckout(USER_ID, "cs_test_1")).isEqualTo(42L);

        verifyNoInteractions(cartCheckoutWriter);
    }

    @Test
    void sessionFromBeforeOrdersStillClearsTheCartAndHasNoOrderId() throws Exception {
        when(stripeGateway.retrieveSession("cs_test_1")).thenReturn(session("7", "paid", "3:1"));

        assertThat(service.confirmCheckout(USER_ID, "cs_test_1")).isNull();

        verify(cartCheckoutWriter).removePaidLines(USER_ID, "cs_test_1", Map.of(3L, 1));
    }
}
