package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.OrderEntity;
import com.titangym.ecommerce.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    Optional<OrderEntity> findByStripeSessionId(String stripeSessionId);

    /** The caller's orders, newest first (items are loaded separately in one query for the page). */
    @Query(value = "select o from OrderEntity o where o.userId = :userId order by o.createdAt desc, o.id desc",
            countQuery = "select count(o) from OrderEntity o where o.userId = :userId")
    Page<OrderEntity> findPageByUserId(@Param("userId") Long userId, Pageable pageable);

    /** One order with its items, only if it belongs to the user. */
    @Query("select distinct o from OrderEntity o left join fetch o.items where o.id = :id and o.userId = :userId")
    Optional<OrderEntity> findOwnedWithItems(@Param("id") Long id, @Param("userId") Long userId);

    /** True when the user has an order in the given status that contains the product. */
    @Query("select count(i) > 0 from OrderItemEntity i join i.order o "
            + "where o.userId = :userId and o.status = :status and i.productId = :productId")
    boolean hasOrderedProduct(@Param("userId") Long userId, @Param("productId") Long productId,
                              @Param("status") OrderStatus status);
}
