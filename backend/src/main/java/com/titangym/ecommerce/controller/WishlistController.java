package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.WishlistDTO.WishlistItemResponseDTO;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.WishlistService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The signed-in user's wishlist. Protected by SecurityConfig (anyRequest().authenticated()); the user id is
 * always taken from the authenticated principal, never from the request.
 */
@RestController
@RequestMapping("/api/v1/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<List<WishlistItemResponseDTO>> getWishlist(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(wishlistService.list(userPrincipal.getUser().getId()));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<WishlistItemResponseDTO> addToWishlist(@PathVariable Long productId,
                                                                 @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(wishlistService.add(userPrincipal.getUser().getId(), productId));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> removeFromWishlist(@PathVariable Long productId,
                                                   @AuthenticationPrincipal UserPrincipal userPrincipal) {
        wishlistService.remove(userPrincipal.getUser().getId(), productId);
        return ResponseEntity.noContent().build();
    }
}
