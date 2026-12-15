package com.titangym.ecommerce.dto.OrderDTO;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One row of the caller's order list. {@code total} is rupees; {@code itemCount} is units bought,
 * {@code lineCount} the number of different products.
 */
public record OrderSummaryDTO(Long id, Instant createdAt, String status, BigDecimal total, int itemCount,
                              int lineCount, String firstImageUrl, String firstItemName) {
}
