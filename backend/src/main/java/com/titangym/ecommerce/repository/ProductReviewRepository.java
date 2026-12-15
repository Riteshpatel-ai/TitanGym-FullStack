package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.ProductReviewEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductReviewRepository extends JpaRepository<ProductReviewEntity, Long> {

    /** A product's reviews, newest first, with the author loaded in the same query. */
    @Query(value = "select r from ProductReviewEntity r join fetch r.user where r.product.id = :productId "
            + "order by r.createdAt desc, r.id desc",
            countQuery = "select count(r) from ProductReviewEntity r where r.product.id = :productId")
    Page<ProductReviewEntity> findPageByProductId(@Param("productId") Long productId, Pageable pageable);

    @Query("select r from ProductReviewEntity r join fetch r.user where r.product.id = :productId and r.user.id = :userId")
    Optional<ProductReviewEntity> findByProductIdAndUserId(@Param("productId") Long productId,
                                                           @Param("userId") Long userId);

    /** Count of reviews per star rating for one product. */
    @Query("select new com.titangym.ecommerce.repository.RatingBucket(r.rating, count(r)) "
            + "from ProductReviewEntity r where r.product.id = :productId group by r.rating")
    List<RatingBucket> countByRating(@Param("productId") Long productId);

    /** Average and count for several products in one query; products without reviews are absent. */
    @Query("select new com.titangym.ecommerce.repository.RatingSummary(r.product.id, avg(r.rating), count(r)) "
            + "from ProductReviewEntity r where r.product.id in :productIds group by r.product.id")
    List<RatingSummary> summarize(@Param("productIds") Collection<Long> productIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ProductReviewEntity r where r.product.id = :productId and r.user.id = :userId")
    int deleteByProductIdAndUserId(@Param("productId") Long productId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ProductReviewEntity r where r.product.id = :productId")
    int deleteAllByProductId(@Param("productId") Long productId);
}
