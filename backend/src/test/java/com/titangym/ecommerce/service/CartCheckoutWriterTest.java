package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.ProcessedCheckoutEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProcessedCheckoutRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartCheckoutWriterTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProcessedCheckoutRepository processedCheckoutRepository;

    private CartCheckoutWriter writer;

    @BeforeEach
    void setUp() {
        writer = new CartCheckoutWriter(cartItemRepository, processedCheckoutRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void deletesFullyPaidLinesBeforeReducingTheRest() {
        Map<Long, Integer> paid = new LinkedHashMap<>();
        paid.put(3L, 1);
        paid.put(5L, 3);

        writer.removePaidLines(7L, "cs_test_1", paid);

        // Delete first: reducing first could leave a quantity <= paid that the delete would then remove.
        InOrder order = inOrder(processedCheckoutRepository, cartItemRepository);
        order.verify(processedCheckoutRepository).saveAndFlush(org.mockito.ArgumentMatchers.any(ProcessedCheckoutEntity.class));
        order.verify(cartItemRepository).deleteOwnedLineIfPaidInFull(3L, 7L, 1);
        order.verify(cartItemRepository).reduceOwnedLineQuantity(3L, 7L, 1);
        order.verify(cartItemRepository).deleteOwnedLineIfPaidInFull(5L, 7L, 3);
        order.verify(cartItemRepository).reduceOwnedLineQuantity(5L, 7L, 3);
    }

    @Test
    void recordsTheStripeSessionBeforeChangingTheCart() {
        assertThat(writer.removePaidLines(7L, "cs_test_1", Map.of(3L, 1))).isTrue();

        ArgumentCaptor<ProcessedCheckoutEntity> saved = ArgumentCaptor.forClass(ProcessedCheckoutEntity.class);
        verify(processedCheckoutRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStripeSessionId()).isEqualTo("cs_test_1");
        assertThat(saved.getValue().getUserId()).isEqualTo(7L);
        assertThat(saved.getValue().getProcessedAt()).isEqualTo(NOW);
    }

    @Test
    void alreadyProcessedSessionLeavesTheCartAlone() {
        when(processedCheckoutRepository.existsByStripeSessionId("cs_test_1")).thenReturn(true);

        assertThat(writer.removePaidLines(7L, "cs_test_1", Map.of(3L, 1))).isFalse();

        verifyNoInteractions(cartItemRepository);
    }

    @Test
    void linesAlreadyGoneAreANoOp() {
        when(cartItemRepository.deleteOwnedLineIfPaidInFull(anyLong(), anyLong(), anyInt())).thenReturn(0);
        when(cartItemRepository.reduceOwnedLineQuantity(anyLong(), anyLong(), anyInt())).thenReturn(0);

        assertThatCode(() -> writer.removePaidLines(7L, "cs_test_1", Map.of(3L, 1))).doesNotThrowAnyException();
    }

    @Test
    void runsInItsOwnTransaction() throws Exception {
        assertThat(CartCheckoutWriter.class.getMethod("removePaidLines", Long.class, String.class, Map.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }
}
