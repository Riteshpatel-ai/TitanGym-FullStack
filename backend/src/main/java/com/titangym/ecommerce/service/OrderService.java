package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.OrderDTO.OrderDetailDTO;
import com.titangym.ecommerce.dto.OrderDTO.OrderItemDTO;
import com.titangym.ecommerce.dto.OrderDTO.OrderPageDTO;
import com.titangym.ecommerce.dto.OrderDTO.OrderSummaryDTO;
import com.titangym.ecommerce.dto.OrderDTO.ShippingDTO;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderItemEntity;
import com.titangym.ecommerce.model.ShippingAddress;
import com.titangym.ecommerce.repository.OrderItemRepository;
import com.titangym.ecommerce.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Read side of orders: only ever the caller's own. */
@Service
public class OrderService {

    static final String ORDER_NOT_FOUND = "Order not found.";
    private static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    /** The caller's orders, newest first. Two queries per page (orders, then their items). */
    @Transactional(readOnly = true)
    public OrderPageDTO list(Long userId, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or more.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        Page<OrderEntity> orders = orderRepository.findPageByUserId(userId, PageRequest.of(page, size));
        List<Long> ids = orders.getContent().stream().map(OrderEntity::getId).toList();
        Map<Long, List<OrderItemEntity>> itemsByOrder = ids.isEmpty() ? Map.of()
                : orderItemRepository.findByOrderIds(ids).stream()
                .collect(Collectors.groupingBy(item -> item.getOrder().getId()));

        List<OrderSummaryDTO> summaries = orders.getContent().stream().map(order -> {
            List<OrderItemEntity> items = itemsByOrder.getOrDefault(order.getId(), List.of());
            OrderItemEntity first = items.isEmpty() ? null : items.get(0);
            return new OrderSummaryDTO(order.getId(), order.getCreatedAt(), order.getStatus().name(),
                    rupees(order.getTotalPaise()), items.stream().mapToInt(OrderItemEntity::getQuantity).sum(),
                    (int) items.stream().map(OrderItemEntity::getProductId).distinct().count(),
                    first == null ? null : first.getImageUrl(), first == null ? null : first.getProductName());
        }).toList();
        return new OrderPageDTO(summaries, orders.getTotalPages(), orders.getTotalElements(), orders.getNumber());
    }

    /** @throws NotFoundException when the order does not exist or is someone else's */
    @Transactional(readOnly = true)
    public OrderDetailDTO get(Long userId, Long orderId) {
        OrderEntity order = orderRepository.findOwnedWithItems(orderId, userId)
                .orElseThrow(() -> new NotFoundException(ORDER_NOT_FOUND));
        List<OrderItemDTO> items = order.getItems().stream()
                .map(item -> new OrderItemDTO(item.getProductId(), item.getProductName(), item.getImageUrl(),
                        rupees(item.getUnitPricePaise()), item.getQuantity(),
                        rupees(item.getUnitPricePaise() * item.getQuantity())))
                .toList();
        return new OrderDetailDTO(order.getId(), order.getCreatedAt(), order.getStatus().name(),
                rupees(order.getTotalPaise()), items, shipping(order.getShipping()));
    }

    static BigDecimal rupees(long paise) {
        return BigDecimal.valueOf(paise, 2);
    }

    private static ShippingDTO shipping(ShippingAddress address) {
        if (address == null) {
            return new ShippingDTO(null, null, null, null, null, null);
        }
        return new ShippingDTO(address.getName(), address.getPhone(), address.getAddress(), address.getCity(),
                address.getState(), address.getPostal());
    }
}
