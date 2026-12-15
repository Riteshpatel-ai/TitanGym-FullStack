package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.ProductReviewRepository;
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

/**
 * Wishlist FR-007 (ported from origin/main): deleting a product removes it from every cart and wishlist (and its
 * reviews, which hold a foreign key to it) before the product row goes. Orders are snapshots and are not touched.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private WishlistItemRepository wishlistItemRepository;
    @Mock
    private ProductReviewRepository productReviewRepository;
    @Mock
    private ProductEnricher productEnricher;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, cartItemRepository, new ProductMapper(),
                productEnricher, wishlistItemRepository, productReviewRepository, true);
    }

    @Test
    void deleteProductRemovesCartWishlistAndReviewRowsBeforeTheProduct() {
        ProductEntity product = gymProduct();
        when(productRepository.findById(42L)).thenReturn(Optional.of(product));

        productService.deleteProduct(42L);

        InOrder order = inOrder(cartItemRepository, wishlistItemRepository, productReviewRepository, productRepository);
        order.verify(cartItemRepository).deleteByProductId(42L);
        order.verify(wishlistItemRepository).deleteAllByProductId(42L);
        order.verify(productReviewRepository).deleteAllByProductId(42L);
        order.verify(productRepository).delete(product);
    }

    @Test
    void deleteUnknownProductTouchesNothing() {
        when(productRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.deleteProduct(42L)).isInstanceOf(ResponseStatusException.class);
        verify(wishlistItemRepository, never()).deleteAllByProductId(anyLong());
        verify(cartItemRepository, never()).deleteByProductId(anyLong());
        verify(productReviewRepository, never()).deleteAllByProductId(anyLong());
        verify(productRepository, never()).delete(any(ProductEntity.class));
    }

    /** D5: prices are stored in rupees; the API returns the stored price, with no x83 display conversion. */
    @Test
    void getProductByIdReturnsTheStoredRupeePriceUnchanged() {
        when(productRepository.findById(42L)).thenReturn(Optional.of(gymProduct()));

        ProductResponseDTO dto = productService.getProductById(42L, null);

        assertThat(dto.getPrice()).isEqualByComparingTo("2499.00");
    }

    private static ProductEntity gymProduct() {
        return new ProductEntity(42L, "Test Dumbbell", "Strength training gear", new BigDecimal("2499.00"),
                "img.png", "equipment", 5);
    }
}
