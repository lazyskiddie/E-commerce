package com.ecom.ProductService.events;

// Published to topic "inventory.result" (consumed by OrderService)
public record InventoryResultEvent(Long orderId, String userId, boolean success, String reason) {
}
