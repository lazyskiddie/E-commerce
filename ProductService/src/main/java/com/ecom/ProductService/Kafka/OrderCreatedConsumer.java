package com.ecom.ProductService.Kafka;

import com.ecom.ProductService.Services.InventoryService;
import com.ecom.ProductService.events.EventJson;
import com.ecom.ProductService.events.InventoryResultEvent;
import com.ecom.ProductService.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCreatedConsumer {

    private final InventoryService inventoryService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @KafkaListener(topics = Topics.ORDER_CREATED)
    public void onOrderCreated(String payload) {
        OrderCreatedEvent event = EventJson.fromJson(payload, OrderCreatedEvent.class);
        log.info("order.created received for order {}", event.orderId());

        InventoryResultEvent result = inventoryService.reserve(event);

        // key = orderId keeps all messages of one order in the same partition (ordered)
        kafkaTemplate.send(Topics.INVENTORY_RESULT, String.valueOf(result.orderId()), EventJson.toJson(result));
        log.info("inventory.result sent for order {} success={}", result.orderId(), result.success());
    }
}