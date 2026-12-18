package com.ecom.ProductService.Repositories;

import com.ecom.ProductService.Models.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Page<Product> findByActiveTrue(Pageable pageable);

    // Entity name is "Product" (the old query said "products", which is the TABLE name and fails at startup)
    @Query("SELECT p FROM Product p WHERE p.active = true AND p.blockQuantity > 0 "
            + "AND LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Product> searchProducts(@Param("keyword") String keyword);

    // Atomic "decrement if enough stock". Returns 1 if it worked, 0 if not enough stock / inactive.
    // Doing the check inside the UPDATE avoids the read-then-write race between two orders.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Product p SET p.blockQuantity = p.blockQuantity - :qty "
            + "WHERE p.id = :id AND p.active = true AND p.blockQuantity >= :qty")
    int decrementStock(@Param("id") Long id, @Param("qty") int qty);
}
