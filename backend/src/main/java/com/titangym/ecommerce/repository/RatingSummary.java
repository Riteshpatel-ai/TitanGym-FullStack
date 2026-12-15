package com.titangym.ecommerce.repository;

/** Average rating and review count of one product (JPQL constructor projection). */
public record RatingSummary(Long productId, Double average, Long count) {
}
