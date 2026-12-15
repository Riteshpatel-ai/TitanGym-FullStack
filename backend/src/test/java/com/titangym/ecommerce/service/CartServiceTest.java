package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.CartDTO.CartRequestDTO;
import com.titangym.ecommerce.dto.CartDTO.QuantityUpdateRequest;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.mapper.CartMapper;
import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock private CartItemRepository cartItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductRepository productRepository;
    @Mock private CartMapper cartMapper;
    @Mock private ProductEnricher productEnricher;

    @InjectMocks
    private CartService cartService;

    private final UserEntity user = new UserEntity(7L, "testuser", "hashed", "t@example.com");
    private final ProductEntity product =
            new ProductEntity(10L, "Gloves", "desc", new BigDecimal("499"), "/img.jpg", "accessories", 50);

    private CartItemEntity addAndCaptureSaved(int requestedQty) {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(userRepository.findById(Long.valueOf(7L))).thenReturn(Optional.of(user));
        when(cartItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        cartService.addCartItem(7L, new CartRequestDTO(10L, requestedQty));

        ArgumentCaptor<CartItemEntity> captor = ArgumentCaptor.forClass(CartItemEntity.class);
        verify(cartItemRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void newLineStoresClampedQuantity() {
        when(cartItemRepository.findByUserIdAndProductId(7L, 10L)).thenReturn(Optional.empty());

        assertThat(addAndCaptureSaved(0).getQuantity()).isEqualTo(1);
    }

    @Test
    void existingLineStoresClampedQuantity() {
        when(cartItemRepository.findByUserIdAndProductId(7L, 10L))
                .thenReturn(Optional.of(new CartItemEntity(1L, user, product, 2)));

        assertThat(addAndCaptureSaved(-3).getQuantity()).isEqualTo(1);
    }

    @Test
    void addingMoreThanStockIsRejectedAndNothingIsSaved() {
        ProductEntity creatine = new ProductEntity(11L, "Creatine", "desc", new BigDecimal("999"), "/c.jpg",
                "supplements", 3);
        when(productRepository.findById(11L)).thenReturn(Optional.of(creatine));
        when(userRepository.findById(Long.valueOf(7L))).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> cartService.addCartItem(7L, new CartRequestDTO(11L, 4)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Not enough product in stock");
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void addingExactlyTheStockIsAllowed() {
        when(cartItemRepository.findByUserIdAndProductId(7L, 10L)).thenReturn(Optional.empty());

        assertThat(addAndCaptureSaved(50).getQuantity()).isEqualTo(50);
    }

    @Test
    void raisingALineAboveStockIsRejected() {
        ProductEntity creatine = new ProductEntity(11L, "Creatine", "desc", new BigDecimal("999"), "/c.jpg",
                "supplements", 3);
        when(cartItemRepository.findById(5L)).thenReturn(Optional.of(new CartItemEntity(5L, user, creatine, 1)));

        QuantityUpdateRequest four = new QuantityUpdateRequest();
        four.setQuantity(4);

        assertThatThrownBy(() -> cartService.patchCartItemQty(7L, 5L, four))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Not enough product in stock");
        verify(cartItemRepository, never()).save(any());
    }
}
