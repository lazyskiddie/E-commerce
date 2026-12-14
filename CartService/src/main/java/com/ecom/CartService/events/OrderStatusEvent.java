package com.ecom.CartService.events;

import java.util.List;

// Consumed from topic "order.status" (published by OrderService). status = CONFIRMED / CANCELLED.
// items = what the order contained (null when sent by an older OrderService).
public record OrderStatusEvent(Long orderId, String userId, String status, List<Item> items) {

    public record Item(String productId, Integer quantity) {
    }
}
