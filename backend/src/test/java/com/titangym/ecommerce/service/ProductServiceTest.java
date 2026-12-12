package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private WishlistItemRepository wishlistItemRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, cartItemRepository, wishlistItemRepository,
                new ProductMapper());
    }

    @Test
    void deleteProductRemovesWishlistAndCartItemsBeforeTheProduct() {
        ProductEntity product = gymProduct();
        when(productRepository.findById(42L)).thenReturn(Optional.of(product));

        productService.deleteProduct(42L);

        InOrder wishlistFirst = inOrder(wishlistItemRepository, productRepository);
        wishlistFirst.verify(wishlistItemRepository).deleteByProductId(42L);
        wishlistFirst.verify(productRepository).delete(product);

        InOrder cartFirst = inOrder(cartItemRepository, productRepository);
        cartFirst.verify(cartItemRepository).deleteByProductId(42L);
        cartFirst.verify(productRepository).delete(product);
    }

    @Test
    void deleteUnknownProductTouchesNothing() {
        when(productRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.deleteProduct(42L)).isInstanceOf(ResponseStatusException.class);
        verify(wishlistItemRepository, never()).deleteByProductId(anyLong());
        verify(cartItemRepository, never()).deleteByProductId(anyLong());
        verify(productRepository, never()).delete(any());
    }

    @Test
    void getProductByIdStillConvertsPriceToInr() {
        when(productRepository.findById(42L)).thenReturn(Optional.of(gymProduct()));

        ProductResponseDTO dto = productService.getProductById(42L);

        assertThat(dto.getPrice()).isEqualByComparingTo("830.00");
    }

    private static ProductEntity gymProduct() {
        return new ProductEntity(42L, "Test Dumbbell", "Strength training gear", new BigDecimal("10.00"),
                "img.png", "equipment", 5);
    }
}
