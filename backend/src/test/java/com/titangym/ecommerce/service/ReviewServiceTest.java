package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ReviewDTO.ReviewDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewPageDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewRequestDTO;
import com.titangym.ecommerce.exception.ForbiddenException;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.model.OrderStatus;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ProductReviewEntity;
import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.repository.OrderRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.ProductReviewRepository;
import com.titangym.ecommerce.repository.RatingBucket;
import com.titangym.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final long PRODUCT_ID = 10L;
    private static final long USER_ID = 7L;

    @Mock
    private ProductReviewRepository reviewRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PlatformTransactionManager transactionManager;

    private ReviewService service;
    private ProductEntity product;
    private UserEntity me;
    private UserEntity other;

    @BeforeEach
    void setUp() {
        service = new ReviewService(reviewRepository, productRepository, orderRepository, userRepository,
                Clock.fixed(NOW, ZoneOffset.UTC), transactionManager);
        product = new ProductEntity(PRODUCT_ID, "Gloves", "d", new BigDecimal("499"), "/g.jpg", "accessories", 5);
        me = new UserEntity(USER_ID, "testbuyer", "hashed", "buyer@example.test");
        other = new UserEntity(8L, "testother", "hashed", "other@example.test");
    }

    @Test
    void nonBuyerCannotReview() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(false);

        assertThatThrownBy(() -> service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(5, "Nice")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only customers who bought this can review it.");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void buyerCreatesReview() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(true);
        when(reviewRepository.findByProductIdAndUserId(PRODUCT_ID, USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(Long.valueOf(USER_ID))).thenReturn(Optional.of(me));
        when(reviewRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReviewDTO review = service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(4, "  Solid grip  "));

        assertThat(review.rating()).isEqualTo(4);
        assertThat(review.comment()).isEqualTo("Solid grip");
        assertThat(review.author()).isEqualTo("testbuyer");
        assertThat(review.mine()).isTrue();
    }

    @Test
    void secondReviewUpdatesTheFirstInsteadOfAddingOne() {
        ProductReviewEntity existing = new ProductReviewEntity(product, me, 2, "meh", NOW.minusSeconds(3600));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(true);
        when(reviewRepository.findByProductIdAndUserId(PRODUCT_ID, USER_ID)).thenReturn(Optional.of(existing));

        ReviewDTO review = service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(5, ""));

        assertThat(review.rating()).isEqualTo(5);
        assertThat(review.comment()).isNull();
        assertThat(review.updatedAt()).isEqualTo(NOW);
        assertThat(review.createdAt()).isEqualTo(NOW.minusSeconds(3600));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void unknownProductIs404() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(5, null)))
                .isInstanceOf(NotFoundException.class).hasMessage("Product not found.");
    }

    @Test
    void listAddsPerStarCountsAverageAndTheCallersState() {
        ProductReviewEntity mine = new ProductReviewEntity(product, me, 5, "Great", NOW);
        ProductReviewEntity theirs = new ProductReviewEntity(product, other, 4, null, NOW);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(reviewRepository.findPageByProductId(PRODUCT_ID, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(theirs, mine), PageRequest.of(0, 10), 2));
        when(reviewRepository.countByRating(PRODUCT_ID))
                .thenReturn(List.of(new RatingBucket(5, 2L), new RatingBucket(4, 1L)));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(true);
        when(reviewRepository.findByProductIdAndUserId(PRODUCT_ID, USER_ID)).thenReturn(Optional.of(mine));

        ReviewPageDTO page = service.list(PRODUCT_ID, USER_ID, 0, 10);

        assertThat(page.reviewCount()).isEqualTo(3);
        assertThat(page.averageRating()).isEqualTo(4.7);
        assertThat(page.ratingCounts()).containsExactly(
                java.util.Map.entry("1", 0L), java.util.Map.entry("2", 0L), java.util.Map.entry("3", 0L),
                java.util.Map.entry("4", 1L), java.util.Map.entry("5", 2L));
        assertThat(page.canReview()).isTrue();
        assertThat(page.myReview().rating()).isEqualTo(5);
        assertThat(page.reviews()).extracting(ReviewDTO::mine).containsExactly(false, true);
        assertThat(page.reviews()).extracting(ReviewDTO::author).containsExactly("testother", "testbuyer");
    }

    @Test
    void productWithoutReviewsHasNullAverage() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(reviewRepository.findPageByProductId(PRODUCT_ID, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));
        when(reviewRepository.countByRating(PRODUCT_ID)).thenReturn(List.of());

        ReviewPageDTO page = service.list(PRODUCT_ID, USER_ID, 0, 10);

        assertThat(page.averageRating()).isNull();
        assertThat(page.reviewCount()).isZero();
        assertThat(page.canReview()).isFalse();
        assertThat(page.myReview()).isNull();
    }

    @Test
    void doubleSubmitThatLosesTheUniqueInsertIsRetriedAsAnUpdate() {
        ProductReviewEntity winner = new ProductReviewEntity(product, me, 3, "first tab", NOW.minusSeconds(1));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(true);
        when(reviewRepository.findByProductIdAndUserId(PRODUCT_ID, USER_ID))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(userRepository.findById(Long.valueOf(USER_ID))).thenReturn(Optional.of(me));
        when(reviewRepository.save(any())).thenThrow(new DataIntegrityViolationException(
                "could not execute statement; constraint [uq_product_reviews_product_user]"));

        ReviewDTO review = service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(5, "second tab"));

        assertThat(review.rating()).isEqualTo(5);
        assertThat(review.comment()).isEqualTo("second tab");
        // Each attempt runs in its own transaction: the failed one is rolled back, the retry committed.
        verify(transactionManager, times(2)).getTransaction(any());
        verify(transactionManager).rollback(any());
    }

    @Test
    void otherIntegrityFailuresAreNotRetried() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(orderRepository.hasOrderedProduct(USER_ID, PRODUCT_ID, OrderStatus.PAID)).thenReturn(true);
        when(reviewRepository.findByProductIdAndUserId(PRODUCT_ID, USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(Long.valueOf(USER_ID))).thenReturn(Optional.of(me));
        when(reviewRepository.save(any())).thenThrow(new DataIntegrityViolationException("fk_something_else"));

        assertThatThrownBy(() -> service.upsertMine(PRODUCT_ID, USER_ID, new ReviewRequestDTO(5, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(reviewRepository, times(1)).save(any());
    }

    @Test
    void recognisesTheReviewConstraintInPostgresAndH2Messages() {
        DataIntegrityViolationException postgres = new DataIntegrityViolationException("insert failed",
                new RuntimeException("ERROR: duplicate key value violates unique constraint \"uq_product_reviews_product_user\""));
        DataIntegrityViolationException h2 = new DataIntegrityViolationException("insert failed",
                new RuntimeException("Unique index or primary key violation: \"PUBLIC.UQ_PRODUCT_REVIEWS_PRODUCT_USER_INDEX_8 ON PUBLIC.PRODUCT_REVIEWS\""));

        assertThat(ReviewService.isUniqueReviewViolation(postgres)).isTrue();
        assertThat(ReviewService.isUniqueReviewViolation(h2)).isTrue();
        assertThat(ReviewService.isUniqueReviewViolation(new DataIntegrityViolationException("fk_x"))).isFalse();
    }
}
