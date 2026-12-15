package com.titangym.ecommerce.dto.ReviewDTO;

import java.util.List;
import java.util.Map;

/** {@code GET /api/v1/products/{id}/reviews}: one page plus the product's rating summary for the caller. */
public record ReviewPageDTO(List<ReviewDTO> reviews, int totalPages, long totalItems, int currentPage,
                            Double averageRating, long reviewCount, Map<String, Long> ratingCounts,
                            boolean canReview, ReviewDTO myReview) {
}
