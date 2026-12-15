package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.CartItemEntity;
import com.titangym.ecommerce.model.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItemEntity, Long> {

    /**
     * Finds a CartItemEntity by its user ID.
     *
     * @param userId id of the user
     * @return the List of CartItemEntities if found, otherwise null
     */
    List<CartItemEntity> findByUserId(Long userId);

    Optional<CartItemEntity> findByUserIdAndProductId(Long userId, Long productId);

    void deleteByProductId(Long id);

    /**
     * Deletes the user's cart line when the paid quantity covers all of it. A bulk statement, so a line
     * that is already gone (e.g. a concurrent confirm) affects 0 rows instead of failing.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CartItemEntity c where c.id = :id and c.user.id = :userId and c.quantity <= :paidQty")
    int deleteOwnedLineIfPaidInFull(@Param("id") Long id, @Param("userId") Long userId, @Param("paidQty") int paidQty);

    /**
     * Reduces the user's cart line by the paid quantity when the line holds more than was paid for.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CartItemEntity c set c.quantity = c.quantity - :paidQty "
            + "where c.id = :id and c.user.id = :userId and c.quantity > :paidQty")
    int reduceOwnedLineQuantity(@Param("id") Long id, @Param("userId") Long userId, @Param("paidQty") int paidQty);
}
