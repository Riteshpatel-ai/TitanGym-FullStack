package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.OrderItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItemEntity, Long> {

    /** Items of several orders in one query, in insertion order. */
    @Query("select i from OrderItemEntity i where i.order.id in :orderIds order by i.id")
    List<OrderItemEntity> findByOrderIds(@Param("orderIds") Collection<Long> orderIds);
}
