package com.ecom.ProductService.Repositories;

import com.ecom.ProductService.Models.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    // Plain INSERT on purpose (NOT save()): save() on an entity with an assigned id is a merge, which would silently
    // OVERWRITE a reservation another consumer committed a moment ago. A plain INSERT fails with a duplicate-key
    // error instead, which rolls back this transaction's stock decrements.
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO stock_reservations (order_id, user_id, status, reason) "
            + "VALUES (:orderId, :userId, 'RESERVED', NULL)", nativeQuery = true)
    int insertReserved(@Param("orderId") Long orderId, @Param("userId") String userId);

    // Remember a rejection only if nothing is stored for this order yet; an existing row always wins.
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO stock_reservations (order_id, user_id, status, reason) "
            + "VALUES (:orderId, :userId, 'REJECTED', :reason) "
            + "ON DUPLICATE KEY UPDATE order_id = order_id", nativeQuery = true)
    int insertRejectedIfAbsent(@Param("orderId") Long orderId, @Param("userId") String userId,
                               @Param("reason") String reason);
}
