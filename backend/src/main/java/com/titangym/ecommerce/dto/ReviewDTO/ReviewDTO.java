package com.titangym.ecommerce.dto.ReviewDTO;

import java.time.Instant;

/** A review as shown to shoppers. {@code author} is the reviewer's username, never the email. */
public record ReviewDTO(Long id, int rating, String comment, String author, Instant createdAt, Instant updatedAt,
                        boolean mine) {
}
