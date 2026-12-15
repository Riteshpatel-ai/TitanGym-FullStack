package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderFulfillmentServiceTest {

    @Mock
    private OrderWriter orderWriter;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderFulfillmentService service;

    @Test
    void concurrentDuplicateThatLosesTheUniqueInsertReturnsTheWinnersOrder() {
        OrderEntity winner = new OrderEntity(7L, "cs_test_1", "INR", null, Instant.now());
        ReflectionTestUtils.setField(winner, "id", 42L);
        when(orderWriter.createOrder("cs_test_1", null)).thenThrow(new DataIntegrityViolationException("duplicate key"));
        when(orderRepository.findByStripeSessionId("cs_test_1")).thenReturn(Optional.of(winner));

        assertThat(service.fulfill("cs_test_1", null)).contains(42L);
    }

    @Test
    void integrityFailureWithoutAnOrderIsNotSwallowed() {
        when(orderWriter.createOrder("cs_test_1", null)).thenThrow(new DataIntegrityViolationException("other"));
        when(orderRepository.findByStripeSessionId("cs_test_1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.fulfill("cs_test_1", null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void writerRunsInItsOwnTransactionAndTheRetryOutsideIt() throws Exception {
        assertThat(OrderWriter.class.getMethod("createOrder", String.class, StripeCharge.class).isAnnotationPresent(Transactional.class))
                .isTrue();
        assertThat(OrderFulfillmentService.class.getMethod("fulfill", String.class, StripeCharge.class)
                .isAnnotationPresent(Transactional.class)).isFalse();
    }
}
