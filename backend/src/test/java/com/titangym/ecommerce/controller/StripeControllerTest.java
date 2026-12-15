package com.titangym.ecommerce.controller;

import com.stripe.exception.ApiConnectionException;
import com.titangym.ecommerce.dto.CheckoutRequestDTO;
import com.titangym.ecommerce.exception.ConflictException;
import com.titangym.ecommerce.exception.GlobalExceptionHandler;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.StripeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StripeControllerTest {

    private static final String VALID_BODY = """
            {"name":"Test Buyer","email":"buyer@example.com","phone":"098765 43210",
             "address":"1 Test Street","city":"Testcity","state":"Teststate","postal":"400001"}
            """;

    private StripeService stripeService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        stripeService = mock(StripeService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new StripeController(stripeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        UserPrincipal principal = new UserPrincipal(new UserEntity(7L, "testuser", "hashed", "t@example.com"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createReturnsCheckoutUrlForCaller() throws Exception {
        when(stripeService.createCheckoutSession(eq(7L), any(CheckoutRequestDTO.class)))
                .thenReturn("https://checkout.stripe.test/pay/cs_test_1");

        mockMvc.perform(post("/api/v1/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://checkout.stripe.test/pay/cs_test_1"));
    }

    @Test
    void badPinAndPhoneReturnFieldErrors() throws Exception {
        String body = """
                {"name":"Test Buyer","email":"not-an-email","phone":"12345",
                 "address":"1 Test Street","city":"Testcity","state":"Teststate","postal":"012345"}
                """;

        mockMvc.perform(post("/api/v1/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.phone").exists())
                .andExpect(jsonPath("$.postal").exists())
                .andExpect(jsonPath("$.email").exists());
        verifyNoInteractions(stripeService);
    }

    @Test
    void emailWithoutDomainDotIsRejected() throws Exception {
        String body = VALID_BODY.replace("buyer@example.com", "buyer@example");

        mockMvc.perform(post("/api/v1/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").exists());
        verifyNoInteractions(stripeService);
    }

    @Test
    void stripeFailureReturns502WithoutInternalDetails() throws Exception {
        when(stripeService.createCheckoutSession(eq(7L), any(CheckoutRequestDTO.class)))
                .thenThrow(new ApiConnectionException("secret internal detail"));

        mockMvc.perform(post("/api/v1/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("The payment service is unavailable. Try again in a minute."));
    }

    @Test
    void stockConflictIs409WithTheMessage() throws Exception {
        when(stripeService.createCheckoutSession(eq(7L), any(CheckoutRequestDTO.class)))
                .thenThrow(new ConflictException("Only 3 left of Creatine Monohydrate, 250 g. Update your cart."));

        mockMvc.perform(post("/api/v1/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Only 3 left of Creatine Monohydrate, 250 g. Update your cart."));
    }

    @Test
    void confirmRejectsMalformedSessionId() throws Exception {
        mockMvc.perform(post("/api/v1/stripe/confirm")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":\"pi_123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.sessionId").exists());
        verifyNoInteractions(stripeService);
    }

    @Test
    void confirmReturnsPaid() throws Exception {
        mockMvc.perform(post("/api/v1/stripe/confirm")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":\"cs_test_abc123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("paid"));
        verify(stripeService).confirmCheckout(7L, "cs_test_abc123");
    }

    @Test
    void confirmReturnsTheOrderId() throws Exception {
        when(stripeService.confirmCheckout(7L, "cs_test_abc123")).thenReturn(42L);

        mockMvc.perform(post("/api/v1/stripe/confirm")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":\"cs_test_abc123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("paid"))
                .andExpect(jsonPath("$.orderId").value(42));
    }

    @Test
    void phoneNormalisationAcceptsCommonIndianFormats() {
        for (String phone : List.of("9876543210", "+91 98765 43210", "+91-98765-43210", "098765 43210", "919876543210")) {
            CheckoutRequestDTO dto = new CheckoutRequestDTO("n", "e@example.com", phone, "a", "c", "s", "400001");
            assertThat(dto.normalisedPhone()).as(phone).isEqualTo("9876543210");
        }
    }
}
