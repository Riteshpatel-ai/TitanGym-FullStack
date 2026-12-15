package com.titangym.ecommerce.dto.OrderDTO;

import java.util.List;

/** {@code GET /api/v1/orders}. */
public record OrderPageDTO(List<OrderSummaryDTO> orders, int totalPages, long totalItems, int currentPage) {
}
