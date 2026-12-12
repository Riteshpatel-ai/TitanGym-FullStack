package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.WishlistDTO.WishlistItemResponseDTO;
import com.titangym.ecommerce.exception.ResourceNotFoundException;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.mapper.WishlistMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.UserRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WishlistServiceTest {

    private static final long USER_ID = 7L;
    private static final long PRODUCT_ID = 42L;

    @Mock
    private WishlistItemRepository wishlistItemRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;

    private WishlistService wishlistService;

    @BeforeEach
    void setUp() {
        WishlistMapper wishlistMapper = new WishlistMapper(new ProductMapper());
        wishlistService = new WishlistService(wishlistItemRepository, productRepository, userRepository, wishlistMapper);
    }

    @Test
    void addSavesNewItemAndReturnsItWithInrPrice() {
        ProductEntity product = gymProduct(PRODUCT_ID, "Test Dumbbell", "10.00");
        UserEntity user = testUser();
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(wishlistItemRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        when(wishlistItemRepository.saveAndFlush(any(WishlistItemEntity.class))).thenAnswer(inv -> {
            WishlistItemEntity saved = inv.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(Instant.parse("2026-12-12T10:00:00Z"));
            return saved;
        });

        WishlistItemResponseDTO dto = wishlistService.add(USER_ID, PRODUCT_ID);

        ArgumentCaptor<WishlistItemEntity> captor = ArgumentCaptor.forClass(WishlistItemEntity.class);
        verify(wishlistItemRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(user);
        assertThat(captor.getValue().getProduct()).isSameAs(product);
        assertThat(dto.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(dto.getAddedAt()).isEqualTo(Instant.parse("2026-12-12T10:00:00Z"));
        assertThat(dto.getProduct().getPrice()).isEqualByComparingTo("830.00");
    }

    @Test
    void addReturnsExistingItemWithoutSaving() {
        ProductEntity product = gymProduct(PRODUCT_ID, "Test Dumbbell", "10.00");
        WishlistItemEntity existing = item(5L, product, "2026-12-01T09:00:00Z");
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(wishlistItemRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.of(existing));

        WishlistItemResponseDTO dto = wishlistService.add(USER_ID, PRODUCT_ID);

        verify(wishlistItemRepository, never()).saveAndFlush(any());
        assertThat(dto.getAddedAt()).isEqualTo(Instant.parse("2026-12-01T09:00:00Z"));
    }

    @Test
    void addReReadsExistingItemWhenConcurrentInsertWins() {
        ProductEntity product = gymProduct(PRODUCT_ID, "Test Dumbbell", "10.00");
        WishlistItemEntity winner = item(9L, product, "2026-12-12T10:00:01Z");
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(wishlistItemRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(userRepository.getReferenceById(USER_ID)).thenReturn(testUser());
        when(wishlistItemRepository.saveAndFlush(any(WishlistItemEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_wishlist_user_product"));

        WishlistItemResponseDTO dto = wishlistService.add(USER_ID, PRODUCT_ID);

        assertThat(dto.getProductId()).isEqualTo(PRODUCT_ID);
        assertThat(dto.getAddedAt()).isEqualTo(Instant.parse("2026-12-12T10:00:01Z"));
    }

    @Test
    void addRethrowsIntegrityViolationWhenNoRowExistsAfterwards() {
        ProductEntity product = gymProduct(PRODUCT_ID, "Test Dumbbell", "10.00");
        DataIntegrityViolationException failure = new DataIntegrityViolationException("fk violation");
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(wishlistItemRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(testUser());
        when(wishlistItemRepository.saveAndFlush(any(WishlistItemEntity.class))).thenThrow(failure);
        when(productRepository.existsById(PRODUCT_ID)).thenReturn(true);

        assertThatThrownBy(() -> wishlistService.add(USER_ID, PRODUCT_ID)).isSameAs(failure);
        verify(productRepository).existsById(PRODUCT_ID);
    }

    @Test
    void addThrowsNotFoundWhenProductIsDeletedBetweenCheckAndInsert() {
        ProductEntity product = gymProduct(PRODUCT_ID, "Test Dumbbell", "10.00");
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(wishlistItemRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(testUser());
        when(wishlistItemRepository.saveAndFlush(any(WishlistItemEntity.class)))
                .thenThrow(new DataIntegrityViolationException("fk_wishlist_product"));
        when(productRepository.existsById(PRODUCT_ID)).thenReturn(false);

        assertThatThrownBy(() -> wishlistService.add(USER_ID, PRODUCT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found");
    }

    @Test
    void addThrowsNotFoundForUnknownProduct() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> wishlistService.add(USER_ID, PRODUCT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found");
        verify(wishlistItemRepository, never()).saveAndFlush(any());
    }

    @Test
    void addThrowsNotFoundForNonGymProduct() {
        ProductEntity product = new ProductEntity(PRODUCT_ID, "Office Chair", "A desk chair", new BigDecimal("50.00"),
                "chair.png", "furniture", 3);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> wishlistService.add(USER_ID, PRODUCT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found");
        verify(wishlistItemRepository, never()).saveAndFlush(any());
    }

    @Test
    void removeDeletesByUserAndProduct() {
        wishlistService.remove(USER_ID, PRODUCT_ID);

        verify(wishlistItemRepository).deleteByUserIdAndProductId(USER_ID, PRODUCT_ID);
    }

    @Test
    void listReturnsGymItemsInRepositoryOrderWithInrPrices() {
        ProductEntity newer = gymProduct(2L, "Test Kettlebell", "20.00");
        ProductEntity nonGym = new ProductEntity(3L, "Office Chair", "A desk chair", new BigDecimal("50.00"),
                "chair.png", "furniture", 3);
        ProductEntity older = gymProduct(1L, "Test Dumbbell", "10.00");
        when(wishlistItemRepository.findAllByUserIdNewestFirst(USER_ID)).thenReturn(List.of(
                item(12L, newer, "2026-12-12T10:00:00Z"),
                item(11L, nonGym, "2026-12-11T10:00:00Z"),
                item(10L, older, "2026-12-10T10:00:00Z")));

        List<WishlistItemResponseDTO> result = wishlistService.list(USER_ID);

        assertThat(result).extracting(WishlistItemResponseDTO::getProductId).containsExactly(2L, 1L);
        assertThat(result.get(0).getProduct().getPrice()).isEqualByComparingTo("1660.00");
        assertThat(result.get(1).getProduct().getPrice()).isEqualByComparingTo("830.00");
    }

    private static ProductEntity gymProduct(long id, String name, String price) {
        return new ProductEntity(id, name, "Strength training gear", new BigDecimal(price), "img.png", "equipment", 5);
    }

    private static UserEntity testUser() {
        return new UserEntity(USER_ID, "test-user", "not-a-real-hash", "test-user@example.test");
    }

    private static WishlistItemEntity item(long id, ProductEntity product, String createdAt) {
        WishlistItemEntity entity = new WishlistItemEntity(testUser(), product);
        entity.setId(id);
        entity.setCreatedAt(Instant.parse(createdAt));
        return entity;
    }
}
