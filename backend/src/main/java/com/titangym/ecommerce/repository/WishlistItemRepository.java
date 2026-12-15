package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.WishlistItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface WishlistItemRepository extends JpaRepository<WishlistItemEntity, Long> {

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    /** The user's saved products, newest first, with the product loaded in the same query. */
    @Query("select w from WishlistItemEntity w join fetch w.product where w.userId = :userId "
            + "order by w.createdAt desc, w.id desc")
    List<WishlistItemEntity> findByUserIdNewestFirst(@Param("userId") Long userId);

    /** Which of the given products the user has saved (one query for a whole page). */
    @Query("select w.product.id from WishlistItemEntity w where w.userId = :userId and w.product.id in :productIds")
    List<Long> findSavedProductIds(@Param("userId") Long userId, @Param("productIds") Collection<Long> productIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WishlistItemEntity w where w.userId = :userId and w.product.id = :productId")
    int deleteByUserIdAndProductId(@Param("userId") Long userId, @Param("productId") Long productId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WishlistItemEntity w where w.product.id = :productId")
    int deleteAllByProductId(@Param("productId") Long productId);
}
