package com.titangym.ecommerce.service;

import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.dto.OrderDTO.OrderSummaryDTO;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderItemEntity;
import com.titangym.ecommerce.repository.OrderItemRepository;
import com.titangym.ecommerce.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @InjectMocks
    private OrderService service;

    @Test
    void someoneElsesOrderIs404() {
        when(orderRepository.findOwnedWithItems(5L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(7L, 5L))
                .isInstanceOf(NotFoundException.class).hasMessage("Order not found.");
    }

    @Test
    void invalidPagingIs400() {
        assertThatThrownBy(() -> service.list(7L, -1, 10)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(7L, 0, 0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(7L, 0, 51)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void paiseBecomeRupees() {
        assertThat(OrderService.rupees(5_499_950L)).isEqualByComparingTo(new BigDecimal("54999.5"));
        assertThat(OrderService.rupees(249_900L)).isEqualByComparingTo(new BigDecimal("2499"));
    }

    @Test
    void summaryCountsUnitsAndDifferentProductsFromOneBatchOfItems() {
        OrderEntity single = new OrderEntity(7L, "cs_test_1", "INR", null, Instant.parse("2026-12-15T10:00:00Z"));
        single.addItem(new OrderItemEntity(30L, "Creatine", 99_900L, 3, "/c.jpg"));
        OrderEntity several = new OrderEntity(7L, "cs_test_2", "INR", null, Instant.parse("2026-12-15T11:00:00Z"));
        several.addItem(new OrderItemEntity(10L, "Whey", 249_900L, 2, "/w.jpg"));
        several.addItem(new OrderItemEntity(20L, "Gloves", 49_900L, 1, "/g.jpg"));
        several.addItem(new OrderItemEntity(40L, "Shaker", 34_900L, 1, "/s.jpg"));
        ReflectionTestUtils.setField(single, "id", 1L);
        ReflectionTestUtils.setField(several, "id", 2L);
        when(orderRepository.findPageByUserId(7L, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(several, single), PageRequest.of(0, 10), 2));
        List<OrderItemEntity> items = new ArrayList<>(single.getItems());
        items.addAll(several.getItems());
        when(orderItemRepository.findByOrderIds(List.of(2L, 1L))).thenReturn(items);

        List<OrderSummaryDTO> orders = service.list(7L, 0, 10).orders();

        assertThat(orders.get(0).itemCount()).isEqualTo(4);
        assertThat(orders.get(0).lineCount()).isEqualTo(3);
        assertThat(orders.get(0).firstItemName()).isEqualTo("Whey");
        assertThat(orders.get(1).itemCount()).isEqualTo(3);
        assertThat(orders.get(1).lineCount()).isEqualTo(1);
        // One query for the whole page's items, never one per order.
        verify(orderItemRepository, times(1)).findByOrderIds(List.of(2L, 1L));
    }
}
