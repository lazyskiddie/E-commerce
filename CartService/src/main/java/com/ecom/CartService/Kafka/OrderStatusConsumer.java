package com.ecom.CartService.Kafka;

import com.ecom.CartService.Services.CartService;
import com.ecom.CartService.events.EventJson;
import com.ecom.CartService.events.OrderStatusEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderStatusConsumer {

    private static final String ORDER_STATUS_TOPIC = "order.status";

    private final CartService cartService;

    // Remove the ordered items from the cart only once the order is CONFIRMED (stock reserved).
    // If the order is CANCELLED the customer keeps the cart and can try again.
    // Idempotent: processed_orders remembers which orders were already applied, so redelivery is harmless.
    @KafkaListener(topics = ORDER_STATUS_TOPIC)
    public void onOrderStatus(String payload) {
        OrderStatusEvent event = EventJson.fromJson(payload, OrderStatusEvent.class);
        if ("CONFIRMED".equals(event.status())) {
            cartService.applyConfirmedOrder(event);
            log.info("Ordered items removed from the cart of user {} (order {})", event.userId(), event.orderId());
        }
    }
}
