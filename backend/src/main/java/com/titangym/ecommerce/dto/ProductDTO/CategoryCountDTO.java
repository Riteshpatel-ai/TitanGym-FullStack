package com.titangym.ecommerce.dto.ProductDTO;

/** One entry of {@code GET /api/v1/products/categories}. */
public record CategoryCountDTO(String category, Long count) {
}
