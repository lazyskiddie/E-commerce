package com.ecom.CartService.Models;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// One row per CONFIRMED order whose items were already taken out of the cart.
// Makes the order.status consumer idempotent (Kafka delivers at-least-once).
@Entity
@Table(name = "processed_orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedOrder {
    @Id
    private Long orderId;
}
