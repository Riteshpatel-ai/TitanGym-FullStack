package com.titangym.ecommerce.service;

import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WishlistServiceTest {

    @Mock
    private WishlistItemRepository wishlistRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductEnricher productEnricher;

    private WishlistService service;
    private final ProductEntity product =
            new ProductEntity(10L, "Gloves", "d", new BigDecimal("499"), "/g.jpg", "accessories", 5);

    @BeforeEach
    void setUp() {
        service = new WishlistService(wishlistRepository, productRepository, new ProductMapper(), productEnricher,
                Clock.systemUTC());
    }

    @Test
    void addingTwiceSavesOnce() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(wishlistRepository.existsByUserIdAndProductId(7L, 10L)).thenReturn(true);

        service.add(7L, 10L);

        verify(wishlistRepository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentDuplicateAddIsIgnored() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(wishlistRepository.saveAndFlush(any(WishlistItemEntity.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatCode(() -> service.add(7L, 10L)).doesNotThrowAnyException();
    }

    @Test
    void unknownProductIs404() {
        when(productRepository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(7L, 10L))
                .isInstanceOf(NotFoundException.class).hasMessage("Product not found.");
    }

    @Test
    void removeIsScopedToTheCaller() {
        service.remove(7L, 10L);

        verify(wishlistRepository).deleteByUserIdAndProductId(7L, 10L);
    }
}
