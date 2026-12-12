package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.WishlistItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WishlistItemRepository extends JpaRepository<WishlistItemEntity, Long> {

    /**
     * A user's wishlist with products loaded, newest first.
     */
    @Query("select w from WishlistItemEntity w join fetch w.product "
            + "where w.user.id = :userId order by w.createdAt desc, w.id desc")
    List<WishlistItemEntity> findAllByUserIdNewestFirst(@Param("userId") Long userId);

    /**
     * One wishlist row with its product loaded (safe to map outside a transaction).
     */
    @Query("select w from WishlistItemEntity w join fetch w.product "
            + "where w.user.id = :userId and w.product.id = :productId")
    Optional<WishlistItemEntity> findByUserIdAndProductId(@Param("userId") Long userId,
                                                          @Param("productId") Long productId);

    @Modifying
    @Query("delete from WishlistItemEntity w where w.user.id = :userId and w.product.id = :productId")
    int deleteByUserIdAndProductId(@Param("userId") Long userId, @Param("productId") Long productId);

    @Modifying
    @Query("delete from WishlistItemEntity w where w.product.id = :productId")
    int deleteByProductId(@Param("productId") Long productId);
}
