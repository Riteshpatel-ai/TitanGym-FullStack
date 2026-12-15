package com.titangym.ecommerce.dto.OrderDTO;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** {@code GET /api/v1/orders/{id}}. {@code total} is rupees. */
public record OrderDetailDTO(Long id, Instant createdAt, String status, BigDecimal total, List<OrderItemDTO> items,
                             ShippingDTO shipping) {
}
