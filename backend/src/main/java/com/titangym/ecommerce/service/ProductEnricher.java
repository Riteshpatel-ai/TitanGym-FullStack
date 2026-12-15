package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.repository.ProductReviewRepository;
import com.titangym.ecommerce.repository.RatingSummary;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Adds averageRating, reviewCount and wishlisted to product DTOs. Two queries for any number of products
 * (ratings, then the caller's wishlist), so a page never causes N+1 queries.
 */
@Component
public class ProductEnricher {

    private final ProductReviewRepository reviewRepository;
    private final WishlistItemRepository wishlistRepository;

    public ProductEnricher(ProductReviewRepository reviewRepository, WishlistItemRepository wishlistRepository) {
        this.reviewRepository = reviewRepository;
        this.wishlistRepository = wishlistRepository;
    }

    /**
     * @param userId the caller, or null when unknown (then nothing is wishlisted)
     */
    public void enrich(Collection<ProductResponseDTO> products, Long userId) {
        List<Long> ids = products.stream().map(ProductResponseDTO::getId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, RatingSummary> ratings = reviewRepository.summarize(ids).stream()
                .collect(Collectors.toMap(RatingSummary::productId, Function.identity()));
        Set<Long> saved = userId == null ? Set.of() : new HashSet<>(wishlistRepository.findSavedProductIds(userId, ids));
        for (ProductResponseDTO product : products) {
            RatingSummary rating = ratings.get(product.getId());
            product.setAverageRating(rating == null ? null : roundRating(rating.average()));
            product.setReviewCount(rating == null ? 0 : rating.count().intValue());
            product.setWishlisted(saved.contains(product.getId()));
        }
    }

    /** One decimal place, half up; null stays null. */
    public static Double roundRating(Double average) {
        return average == null ? null : Math.round(average * 10) / 10.0;
    }
}
