package com.titangym.ecommerce.config;

import com.titangym.ecommerce.controller.CoachAiController;
import com.titangym.ecommerce.controller.OrderController;
import com.titangym.ecommerce.controller.ProductController;
import com.titangym.ecommerce.controller.ReviewController;
import com.titangym.ecommerce.controller.StripeWebhookController;
import com.titangym.ecommerce.controller.WishlistController;
import com.titangym.ecommerce.dto.CoachAiDTO.CoachChatResponseDTO;
import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewDTO;
import com.titangym.ecommerce.exception.ExternalServiceException;
import com.titangym.ecommerce.exception.ForbiddenException;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.exception.ServiceUnavailableException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserRole;
import com.titangym.ecommerce.service.CoachAiService;
import com.titangym.ecommerce.service.JWTService;
import com.titangym.ecommerce.service.OrderService;
import com.titangym.ecommerce.service.ProductFilter;
import com.titangym.ecommerce.service.ProductService;
import com.titangym.ecommerce.service.ReviewService;
import com.titangym.ecommerce.service.StripeWebhookService;
import com.titangym.ecommerce.service.UserSessionService;
import com.titangym.ecommerce.service.WishlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real security chain (SecurityConfig + JwtFilter) in front of the shop controllers, services mocked; no database.
 */
@WebMvcTest(controllers = {ProductController.class, ReviewController.class, StripeWebhookController.class,
        OrderController.class, WishlistController.class, CoachAiController.class}, properties = {
        "app.frontend-url=http://shop.test/",
        "app.cors.extra-origins=https://*.shop-preview.test",
        "app.auth.access-ttl=PT15M",
        "app.auth.refresh-ttl=P30D",
        "app.auth.cookie-secure=true",
        "app.auth.cookie-same-site=Lax"
})
@Import({SecurityConfig.class, AuthConfig.class})
class ShopEndpointsSecurityTest {

    private static final UUID SID = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final String PRODUCT_BODY = """
            {"name":"Test Bar","description":"d","price":999,"imageUrl":"/b.jpg","category":"equipment","quantity":3}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JWTService jwtService;
    @MockitoBean
    private UserSessionService sessionService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private ReviewService reviewService;
    @MockitoBean
    private StripeWebhookService webhookService;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private WishlistService wishlistService;
    @MockitoBean
    private CoachAiService coachAiService;

    @BeforeEach
    void signIn() {
        when(jwtService.parse("user-token")).thenReturn(new JWTService.AccessTokenClaims("testuser", SID));
        when(jwtService.parse("admin-token")).thenReturn(new JWTService.AccessTokenClaims("testadmin", SID));
        UserEntity user = new UserEntity(7L, "testuser", "hashed", "u@example.test");
        UserEntity admin = new UserEntity(1L, "testadmin", "hashed", "a@example.test");
        admin.setRole(UserRole.ADMIN);
        when(sessionService.findActiveUser(SID, "testuser")).thenReturn(Optional.of(user));
        when(sessionService.findActiveUser(SID, "testadmin")).thenReturn(Optional.of(admin));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void customerCannotCreateUpdateOrDeleteProducts() throws Exception {
        mockMvc.perform(post("/api/v1/products").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only admins can change products."));
        mockMvc.perform(put("/api/v1/products/5").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/products/5").header("Authorization", bearer("user-token")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only admins can change products."));
        verifyNoInteractions(productService);
    }

    @Test
    void adminCanCreateAndDeleteProducts() throws Exception {
        when(productService.addProduct(any())).thenReturn(new ProductResponseDTO(9L, "Test Bar", "d",
                new BigDecimal("999"), "/b.jpg", "equipment", 3));

        mockMvc.perform(post("/api/v1/products").header("Authorization", bearer("admin-token"))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.reviewCount").value(0))
                .andExpect(jsonPath("$.wishlisted").value(false))
                .andExpect(jsonPath("$.averageRating").isEmpty());
        mockMvc.perform(delete("/api/v1/products/9").header("Authorization", bearer("admin-token")))
                .andExpect(status().isNoContent());
        verify(productService).deleteProduct(9L);
    }

    @Test
    void anonymousProductWriteIs401() throws Exception {
        mockMvc.perform(delete("/api/v1/products/9")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCanWriteAReviewUnderProducts() throws Exception {
        when(reviewService.upsertMine(eq(5L), eq(7L), any())).thenReturn(
                new ReviewDTO(1L, 5, "Great", "testuser", Instant.parse("2026-12-15T10:00:00Z"),
                        Instant.parse("2026-12-15T10:00:00Z"), true));

        mockMvc.perform(put("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"comment\":\"Great\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author").value("testuser"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.createdAt").value("2026-12-15T10:00:00Z"));
        mockMvc.perform(delete("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token")))
                .andExpect(status().isNoContent());
    }

    @Test
    void reviewValidationAndEligibilityErrorsFollowTheContract() throws Exception {
        mockMvc.perform(put("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rating").value("Choose a rating from 1 to 5."));
        mockMvc.perform(put("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"" + "x".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.comment").exists());

        when(reviewService.upsertMine(eq(5L), eq(7L), any()))
                .thenThrow(new ForbiddenException("Only customers who bought this can review it."));
        mockMvc.perform(put("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only customers who bought this can review it."));
    }

    @Test
    void webhookIsPublicAndAnswersReceived() throws Exception {
        mockMvc.perform(post("/api/v1/stripe/webhook").header("Stripe-Signature", "t=1,v1=abc")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"id\":\"evt_test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(true));
        // The raw body reaches the service byte for byte (the signature covers it).
        verify(webhookService).handle("{\"id\":\"evt_test\"}", "t=1,v1=abc");
    }

    @Test
    void webhookWithoutSecretIs503() throws Exception {
        doThrow(new ServiceUnavailableException("Stripe webhooks are not configured."))
                .when(webhookService).handle(any(), any());

        mockMvc.perform(post("/api/v1/stripe/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Stripe webhooks are not configured."));
    }

    @Test
    void productListPassesFiltersAndRejectsBadValues() throws Exception {
        when(productService.getAllProducts(anyInt(), anyInt(), any(), anyLong())).thenReturn(Map.of(
                "products", List.of(), "totalPages", 0, "totalItems", 0, "currentPage", 0));

        mockMvc.perform(get("/api/v1/products").header("Authorization", bearer("user-token"))
                        .param("category", "supplements").param("minPrice", "1000").param("maxPrice", "2999")
                        .param("sort", "price_desc").param("search", "whey").param("page", "1").param("size", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products").isArray());
        ArgumentCaptor<ProductFilter> filter = ArgumentCaptor.forClass(ProductFilter.class);
        verify(productService).getAllProducts(eq(1), eq(12), filter.capture(), eq(7L));
        assertThat(filter.getValue().category()).isEqualTo("supplements");
        assertThat(filter.getValue().minPrice()).isEqualByComparingTo("1000");

        mockMvc.perform(get("/api/v1/products").header("Authorization", bearer("user-token")).param("sort", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        mockMvc.perform(get("/api/v1/products").header("Authorization", bearer("user-token")).param("minPrice", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        mockMvc.perform(get("/api/v1/products").header("Authorization", bearer("user-token"))
                        .param("minPrice", "3000").param("maxPrice", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void categoriesListCounts() throws Exception {
        when(productService.getCategories()).thenReturn(List.of(new CategoryCountDTO("accessories", 2L)));

        mockMvc.perform(get("/api/v1/products/categories").header("Authorization", bearer("user-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("accessories"))
                .andExpect(jsonPath("$[0].count").value(2));
    }

    @Test
    void someoneElsesOrderIs404() throws Exception {
        when(orderService.get(7L, 5L)).thenThrow(new NotFoundException("Order not found."));

        mockMvc.perform(get("/api/v1/orders/5").header("Authorization", bearer("user-token")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Order not found."));
    }

    @Test
    void wishlistAddAndRemoveAre204() throws Exception {
        mockMvc.perform(put("/api/v1/wishlist/5").header("Authorization", bearer("user-token")))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/wishlist/5").header("Authorization", bearer("user-token")))
                .andExpect(status().isNoContent());
        verify(wishlistService).add(7L, 5L);
        verify(wishlistService).remove(7L, 5L);

        doThrow(new NotFoundException("Product not found.")).when(wishlistService).add(7L, 6L);
        mockMvc.perform(put("/api/v1/wishlist/6").header("Authorization", bearer("user-token")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Product not found."));
    }

    @Test
    void webhookBodyOver64KbIs413AndNeverReachesTheService() throws Exception {
        mockMvc.perform(post("/api/v1/stripe/webhook").header("Stripe-Signature", "t=1,v1=abc")
                        .contentType(MediaType.APPLICATION_JSON).content("a".repeat(64 * 1024 + 1)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error").value("Request too large."));
        verifyNoInteractions(webhookService);
    }

    @Test
    void webhookBodyOfExactly64KbIsPassedOnUnchanged() throws Exception {
        String body = "a".repeat(64 * 1024);

        mockMvc.perform(post("/api/v1/stripe/webhook").header("Stripe-Signature", "t=1,v1=abc")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        verify(webhookService).handle(body, "t=1,v1=abc");
    }

    @Test
    void concurrentWriteConflictIs409WithoutConstraintNames() throws Exception {
        when(reviewService.upsertMine(eq(5L), eq(7L), any())).thenThrow(new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uq_secret_name\" Key (email)=(x@example.test)"));

        mockMvc.perform(put("/api/v1/products/5/reviews/mine").header("Authorization", bearer("user-token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("That was changed at the same time. Try again."))
                .andExpect(content().string(not(containsString("uq_"))))
                .andExpect(content().string(not(containsString("example.test"))));
    }

    @Test
    void coachChatIsPublic() throws Exception {
        when(coachAiService.chat(any())).thenReturn(new CoachChatResponseDTO("Start light.", List.of("Yoga Mat, 6 mm")));

        mockMvc.perform(post("/api/v1/coach/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"beginner plan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Start light."));
    }

    @Test
    void coachChatRejectsOverlongMessagesBeforeCallingTheService() throws Exception {
        String longMessage = "a".repeat(1001);
        mockMvc.perform(post("/api/v1/coach/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + longMessage + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(coachAiService);
    }

    @Test
    void coachUpstreamFailureIs502WithoutInternalDetails() throws Exception {
        when(coachAiService.chat(any())).thenThrow(new ExternalServiceException("Groq request failed with status 401"));

        mockMvc.perform(post("/api/v1/coach/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hi\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("The coach is unavailable right now. Try again in a minute."))
                .andExpect(content().string(not(containsString("Groq"))));
    }

    /** app.cors.extra-origins accepts origin patterns (CORSConfig from origin/main is folded into SecurityConfig). */
    @Test
    void corsOriginPatternFromExtraOriginsIsAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/products").header("Origin", "https://pr-12.shop-preview.test")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://pr-12.shop-preview.test"));
        mockMvc.perform(options("/api/v1/products").header("Origin", "http://evil.test")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
