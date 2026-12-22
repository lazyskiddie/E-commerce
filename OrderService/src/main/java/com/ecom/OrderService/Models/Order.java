package com.ecom.OrderService.Models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders", uniqueConstraints = @UniqueConstraint(name = "uk_orders_user_idem", columnNames = {"user_id", "idempotency_key"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private String userId;
    private BigDecimal totalAmount;

    // One order per (user, key): a double click / client retry returns the existing order instead of creating a
    // second one. NULL is allowed many times (MySQL unique indexes ignore NULL) - used to release a CANCELLED
    // order's automatic key so the customer can try again.
    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    // optimistic locking: two writers on the same order can no longer silently overwrite each other
    @Version
    @Column(name = "version", nullable = false, columnDefinition = "bigint not null default 0")
    private long version;

    @Enumerated(EnumType.STRING)
    private OrderStatus status =  OrderStatus.PENDING;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<OrderItem> items = new ArrayList<>();

    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;

}
