package com.titangym.ecommerce.dto.OrderDTO;

import java.math.BigDecimal;

/** One order line; prices are rupees as charged. */
public record OrderItemDTO(Long productId, String name, String imageUrl, BigDecimal unitPrice, int quantity,
                           BigDecimal lineTotal) {
}
