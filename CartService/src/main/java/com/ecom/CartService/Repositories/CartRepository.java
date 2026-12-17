package com.ecom.CartService.Repositories;

import com.ecom.CartService.Models.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {

    Cart findByUserIdAndProductId(String userId, String productId);
    void deleteByUserIdAndProductId(String userId, String productId);
    List<Cart> findByUserId(String userId);
    void deleteByUserId(String userId);

    // Atomic "add to cart": one statement, so 20 simultaneous adds give ONE row with quantity +20
    // (the old read-then-write produced 16 rows / lost updates). Needs uk_cart_user_product.
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO cart (user_id, product_id, quantity, price, created_at, updated_at) "
            + "VALUES (:userId, :productId, :quantity, :price, NOW(6), NOW(6)) "
            + "ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity), price = VALUES(price), updated_at = NOW(6)",
            nativeQuery = true)
    int upsert(@Param("userId") String userId, @Param("productId") String productId,
               @Param("quantity") int quantity, @Param("price") BigDecimal price);

    // After an order is CONFIRMED: take exactly the ordered quantity out of the cart, nothing else.
    @Transactional
    @Modifying
    @Query("DELETE FROM Cart c WHERE c.userId = :userId AND c.productId = :productId AND c.quantity <= :qty")
    int removeIfFullyOrdered(@Param("userId") String userId, @Param("productId") String productId, @Param("qty") int qty);

    @Transactional
    @Modifying
    @Query("UPDATE Cart c SET c.quantity = c.quantity - :qty WHERE c.userId = :userId AND c.productId = :productId AND c.quantity > :qty")
    int reduceQuantity(@Param("userId") String userId, @Param("productId") String productId, @Param("qty") int qty);
}