package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.ReviewDTO.ReviewDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewPageDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewRequestDTO;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Product reviews (signed-in users; writing needs a paid order with the product, checked in ReviewService). */
@RestController
@RequestMapping("/api/v1/products/{productId}/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public ReviewPageDTO list(@AuthenticationPrincipal UserPrincipal principal,
                              @PathVariable Long productId,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "10") int size) {
        return reviewService.list(productId, principal.getUser().getId(), page, size);
    }

    @PutMapping("/mine")
    public ReviewDTO upsertMine(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable Long productId,
                                @Valid @RequestBody ReviewRequestDTO request) {
        return reviewService.upsertMine(productId, principal.getUser().getId(), request);
    }

    @DeleteMapping("/mine")
    public ResponseEntity<Void> deleteMine(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable Long productId) {
        reviewService.deleteMine(productId, principal.getUser().getId());
        return ResponseEntity.noContent().build();
    }
}
