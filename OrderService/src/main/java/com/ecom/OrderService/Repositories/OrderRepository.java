package com.ecom.OrderService.Repositories;

import com.ecom.OrderService.Models.Order;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecom.OrderService.Models.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // items are fetched together with the order: open-in-view is off, so lazy loading
    // after the query would throw LazyInitializationException when building the response
    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUserId(Long id, String userId);

    @EntityGraph(attributePaths = "items")
    List<Order> findByUserIdOrderByCreatedAtDesc(String userId);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByUserIdAndIdempotencyKey(String userId, String idempotencyKey);

    // items are needed outside the transaction (status event, re-publish), and open-in-view is off
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(Long id);

    // ids only (cheap, can be limited); the sweeper then loads each order with its items
    @Query("SELECT o.id FROM com.ecom.OrderService.Models.Order o WHERE o.status = :status AND o.createdAt < :cutoff ORDER BY o.createdAt")
    List<Long> findIdsByStatusOlderThan(@Param("status") OrderStatus status,
                                        @Param("cutoff") LocalDateTime cutoff,
                                        Pageable pageable);
}
