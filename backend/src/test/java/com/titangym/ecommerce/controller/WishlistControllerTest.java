package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.config.SecurityConfig;
import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.dto.WishlistDTO.WishlistItemResponseDTO;
import com.titangym.ecommerce.exception.ResourceNotFoundException;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.AuthUserDetailService;
import com.titangym.ecommerce.service.JWTService;
import com.titangym.ecommerce.service.WishlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WishlistController.class)
@Import(SecurityConfig.class)
class WishlistControllerTest {

    private static final long USER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WishlistService wishlistService;
    @MockitoBean
    private JWTService jwtService;
    @MockitoBean
    private AuthUserDetailService authUserDetailService;

    private static UserPrincipal principal() {
        return new UserPrincipal(new UserEntity(USER_ID, "test-user", "not-a-real-hash", "test-user@example.test"));
    }

    private static WishlistItemResponseDTO sampleItem() {
        ProductResponseDTO product = new ProductResponseDTO(42L, "Test Dumbbell", "Strength training gear",
                new BigDecimal("830.00"), "img.png", "equipment", 5);
        return new WishlistItemResponseDTO(42L, Instant.parse("2026-12-12T10:00:00Z"), product);
    }

    @Test
    void unauthenticatedRequestsAreForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/wishlist")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/wishlist/42")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/wishlist/42")).andExpect(status().isForbidden());
        verifyNoInteractions(wishlistService);
    }

    @Test
    void getReturnsTheCallersWishlist() throws Exception {
        when(wishlistService.list(USER_ID)).thenReturn(List.of(sampleItem()));

        mockMvc.perform(get("/api/v1/wishlist").with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(42))
                .andExpect(jsonPath("$[0].addedAt").value("2026-12-12T10:00:00Z"))
                .andExpect(jsonPath("$[0].product.name").value("Test Dumbbell"))
                .andExpect(jsonPath("$[0].product.price").value(830.00));
        verify(wishlistService).list(USER_ID);
    }

    @Test
    void putAddsProductForTheCaller() throws Exception {
        when(wishlistService.add(USER_ID, 42L)).thenReturn(sampleItem());

        mockMvc.perform(put("/api/v1/wishlist/42").with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(42))
                .andExpect(jsonPath("$.product.id").value(42));
        verify(wishlistService).add(USER_ID, 42L);
    }

    @Test
    void putUnknownProductReturns404WithErrorBody() throws Exception {
        when(wishlistService.add(anyLong(), anyLong())).thenThrow(new ResourceNotFoundException("Product not found"));

        mockMvc.perform(put("/api/v1/wishlist/999").with(user(principal())))
                .andExpect(status().isNotFound())
                .andExpect(content().json("{\"error\":\"Product not found\"}", true));
    }

    @Test
    void deleteRemovesProductForTheCallerAndReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/wishlist/42").with(user(principal())))
                .andExpect(status().isNoContent());
        verify(wishlistService).remove(USER_ID, 42L);
    }
}
