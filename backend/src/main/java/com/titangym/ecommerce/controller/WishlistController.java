package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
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

/** The caller's wishlist (signed-in users only; see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public List<ProductResponseDTO> list(@AuthenticationPrincipal UserPrincipal principal) {
        return wishlistService.list(principal.getUser().getId());
    }

    @PutMapping("/{productId}")
    public ResponseEntity<Void> add(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long productId) {
        wishlistService.add(principal.getUser().getId(), productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long productId) {
        wishlistService.remove(principal.getUser().getId(), productId);
        return ResponseEntity.noContent().build();
    }
}
