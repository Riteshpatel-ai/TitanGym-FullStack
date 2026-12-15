package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ReviewDTO.ReviewDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewPageDTO;
import com.titangym.ecommerce.dto.ReviewDTO.ReviewRequestDTO;
import com.titangym.ecommerce.exception.BadRequestException;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Product reviews: only buyers (a PAID order with the product) may write one, at most one each. */
@Service
public class ReviewService {

    static final String NOT_A_BUYER = "Only customers who bought this can review it.";
    static final String PRODUCT_NOT_FOUND = "Product not found.";
    private static final int MAX_PAGE_SIZE = 50;
    private static final String UNIQUE_REVIEW = "uq_product_reviews_product_user";

    private final ProductReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public ReviewService(ProductReviewRepository reviewRepository, ProductRepository productRepository,
                         OrderRepository orderRepository, UserRepository userRepository, Clock clock,
                         PlatformTransactionManager transactionManager) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public ReviewPageDTO list(Long productId, Long userId, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or more.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        requireProduct(productId);
        Page<ProductReviewEntity> reviews = reviewRepository.findPageByProductId(productId, PageRequest.of(page, size));

        Map<String, Long> ratingCounts = new LinkedHashMap<>();
        for (int stars = 1; stars <= 5; stars++) {
            ratingCounts.put(String.valueOf(stars), 0L);
        }
        long count = 0;
        long starTotal = 0;
        for (RatingBucket bucket : reviewRepository.countByRating(productId)) {
            ratingCounts.put(String.valueOf(bucket.rating()), bucket.count());
            count += bucket.count();
            starTotal += (long) bucket.rating() * bucket.count();
        }
        Double average = count == 0 ? null : ProductEnricher.roundRating((double) starTotal / count);

        boolean canReview = isBuyer(userId, productId);
        ReviewDTO mine = reviewRepository.findByProductIdAndUserId(productId, userId)
                .map(review -> toDto(review, userId)).orElse(null);
        List<ReviewDTO> items = reviews.getContent().stream().map(review -> toDto(review, userId)).toList();
        return new ReviewPageDTO(items, reviews.getTotalPages(), reviews.getTotalElements(), reviews.getNumber(),
                average, count, ratingCounts, canReview, mine);
    }

    /**
     * Creates or updates the caller's review. A double submit (two tabs, a double click) can race to insert; the
     * loser's transaction rolls back and it is retried once, now as an update, so the caller gets the saved review.
     * Each attempt runs in its own transaction, which is why this method is not {@code @Transactional}.
     *
     * @throws ForbiddenException when the caller has no paid order containing the product
     */
    public ReviewDTO upsertMine(Long productId, Long userId, ReviewRequestDTO request) {
        try {
            return transactionTemplate.execute(status -> upsertOnce(productId, userId, request));
        } catch (DataIntegrityViolationException e) {
            if (!isUniqueReviewViolation(e)) {
                throw e;
            }
            return transactionTemplate.execute(status -> upsertOnce(productId, userId, request));
        }
    }

    /** True when the failure is the one-review-per-user-and-product constraint (Postgres or H2 wording). */
    static boolean isUniqueReviewViolation(DataIntegrityViolationException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains(UNIQUE_REVIEW)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    private ReviewDTO upsertOnce(Long productId, Long userId, ReviewRequestDTO request) {
        ProductEntity product = requireProduct(productId);
        if (!isBuyer(userId, productId)) {
            throw new ForbiddenException(NOT_A_BUYER);
        }
        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        ProductReviewEntity review = reviewRepository.findByProductIdAndUserId(productId, userId)
                .map(existing -> {
                    existing.edit(request.rating(), comment, clock.instant());
                    return existing;
                })
                .orElseGet(() -> {
                    UserEntity user = userRepository.findById(userId)
                            .orElseThrow(() -> new NotFoundException("User not found."));
                    return reviewRepository.save(
                            new ProductReviewEntity(product, user, request.rating(), comment, clock.instant()));
                });
        reviewRepository.flush();
        return toDto(review, userId);
    }

    /** Deletes the caller's review; does nothing when there is none. */
    @Transactional
    public void deleteMine(Long productId, Long userId) {
        reviewRepository.deleteByProductIdAndUserId(productId, userId);
    }

    private ProductEntity requireProduct(Long productId) {
        return productRepository.findById(productId).orElseThrow(() -> new NotFoundException(PRODUCT_NOT_FOUND));
    }

    private boolean isBuyer(Long userId, Long productId) {
        return userId != null && orderRepository.hasOrderedProduct(userId, productId, OrderStatus.PAID);
    }

    private static ReviewDTO toDto(ProductReviewEntity review, Long userId) {
        UserEntity author = review.getUser();
        return new ReviewDTO(review.getId(), review.getRating(), review.getComment(), author.getUsername(),
                review.getCreatedAt(), review.getUpdatedAt(), author.getId().equals(userId));
    }
}
