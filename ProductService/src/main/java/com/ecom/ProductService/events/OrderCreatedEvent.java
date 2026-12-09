package com.ecom.ProductService.events;

import java.util.List;

// Consumed from topic "order.created" (published by OrderService)
public record OrderCreatedEvent(Long orderId, String userId, List<Item> items) {

    public record Item(String productId, Integer quantity) {
    }
}