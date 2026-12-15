package com.titangym.ecommerce.repository;

/** How many reviews of one product gave a given star rating (JPQL constructor projection). */
public record RatingBucket(Integer rating, Long count) {
}
