package com.ecom.ProductService.Models;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// One row per order we already processed. This makes the Kafka consumer idempotent:
// if the same order.created message is delivered twice, stock is NOT decremented twice.
@Entity
@Table(name = "stock_reservations")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockReservation {

    public enum Status { RESERVED, REJECTED }

    @Id
    private Long orderId;

    private String userId;

    @Enumerated(EnumType.STRING)
    private Status status;

    private String reason;
}