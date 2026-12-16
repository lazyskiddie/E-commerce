package com.ecom.OrderService.Kafka;

import com.ecom.OrderService.Models.Order;
import com.ecom.OrderService.events.EventJson;
import com.ecom.OrderService.events.OrderCreatedEvent;
import com.ecom.OrderService.events.OrderStatusEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

 // Publishing now WAITS for the broker's acknowledgement and throws if it fails (it used to be fire-and-forget
 // with only a log line, so a broker hiccup silently lost the event). Callers decide what a failure means:
 //  - Kafka listeners let it propagate -> redelivery (their handlers are idempotent);
 // - createOrder / the sweeper catch it -> the order stays PENDING and is re-published later.
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public void publishOrderCreated(Order order) {
        OrderCreatedEvent event = new OrderCreatedEvent(
                order.getId(),
                order.getUserId(),
                order.getItems().stream()
                        .map(i -> new OrderCreatedEvent.Item(i.getProductId(), i.getQuantity()))
                        .toList());
        send(Topics.ORDER_CREATED, order.getId(), EventJson.toJson(event));
    }

    public void publishOrderStatus(Order order) {
        OrderStatusEvent event = new OrderStatusEvent(
                order.getId(),
                order.getUserId(),
                order.getStatus().name(),
                order.getItems().stream()
                        .map(i -> new OrderStatusEvent.Item(i.getProductId(), i.getQuantity()))
                        .toList());
        send(Topics.ORDER_STATUS, order.getId(), EventJson.toJson(event));
    }

    private void send(String topic, Long orderId, String json) {
        try {
            // key = orderId: every event of one order goes to the same partition, so they stay in order
            kafkaTemplate.send(topic, String.valueOf(orderId), json).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing to " + topic + " for order " + orderId, e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Failed to publish to " + topic + " for order " + orderId, e);
        }
    }
}