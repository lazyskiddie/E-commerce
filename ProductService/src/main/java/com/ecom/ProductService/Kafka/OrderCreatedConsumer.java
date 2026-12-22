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

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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

        // Wait for the broker's ack. If publishing fails we throw, the message is redelivered, reserve() finds the
        // stored reservation and publishes the SAME result again. (Before, a failed async send was silently lost
        // and the order stayed PENDING forever.)
        // key = orderId keeps all messages of one order in the same partition (ordered)
        try {
            kafkaTemplate.send(Topics.INVENTORY_RESULT, String.valueOf(result.orderId()), EventJson.toJson(result))
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing inventory.result for order " + result.orderId(), e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Could not publish inventory.result for order " + result.orderId(), e);
        }
        log.info("inventory.result sent for order {} success={}", result.orderId(), result.success());
    }
}