package com.manemade.repository;

import com.manemade.model.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    Optional<OrderItem> findByIdAndProduct_Seller_Id(Long itemId, Long sellerId);

    @Query("""
            select item from OrderItem item
            join fetch item.order customerOrder
            join fetch item.product product
            where product.seller.id = :sellerId
            order by customerOrder.createdAt desc, customerOrder.id desc
            """)
    List<OrderItem> findSellerOrderItems(@Param("sellerId") Long sellerId);

    @Query("""
            select count(distinct customerOrder.id) from OrderItem item
            join item.order customerOrder
            where item.product.seller.id = :sellerId
              and customerOrder.status <> 'Cancelled'
            """)
    long countSellerOrders(@Param("sellerId") Long sellerId);

    @Query("""
            select count(distinct customerOrder.id) from OrderItem item
            join item.order customerOrder
            where item.product.seller.id = :sellerId
              and item.sellerStatus = 'Processing'
              and customerOrder.status <> 'Cancelled'
            """)
    long countPendingSellerOrders(@Param("sellerId") Long sellerId);

    @Query("""
            select coalesce(sum(item.price * item.quantity), 0) from OrderItem item
            join item.order customerOrder
            where item.product.seller.id = :sellerId
              and item.sellerStatus = 'Delivered'
              and customerOrder.status <> 'Cancelled'
            """)
    Double sumDeliveredSellerSales(@Param("sellerId") Long sellerId);

    @Query("""
            select item from OrderItem item
            join fetch item.order customerOrder
            join fetch item.product product
            where product.seller.id = :sellerId
              and item.sellerStatus = 'Delivered'
              and customerOrder.status <> 'Cancelled'
            order by customerOrder.createdAt desc, customerOrder.id desc
            """)
    List<OrderItem> findDeliveredSellerOrderItems(@Param("sellerId") Long sellerId);
}
