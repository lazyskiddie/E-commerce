package com.ecom.OrderService.events;

import java.util.List;

// Published to topic "order.status" (consumed by CartService, and later e.g. notifications).
// items = what the order contained, so the cart can remove exactly that and nothing else.
public record OrderStatusEvent(Long orderId, String userId, String status, List<Item> items) {

    public record Item(String productId, Integer quantity) {
    }
}