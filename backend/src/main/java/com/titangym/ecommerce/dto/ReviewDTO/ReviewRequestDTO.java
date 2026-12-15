package com.titangym.ecommerce.dto.ReviewDTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code PUT /api/v1/products/{id}/reviews/mine}. */
public record ReviewRequestDTO(
        @NotNull(message = "Choose a rating from 1 to 5.")
        @Min(value = 1, message = "Choose a rating from 1 to 5.")
        @Max(value = 5, message = "Choose a rating from 1 to 5.")
        Integer rating,

        @Size(max = 1000, message = "Comment must be at most 1000 characters.")
        String comment
) {
}
