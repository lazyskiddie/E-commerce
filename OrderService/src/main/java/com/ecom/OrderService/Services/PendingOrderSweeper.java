package com.ecom.OrderService.Services;

import com.ecom.OrderService.Kafka.OrderEventPublisher;
import com.ecom.OrderService.Models.OrderStatus;
import com.ecom.OrderService.Repositories.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

 // Safety net for lost messages: an order that is still PENDING after a while gets its order.created event
 // published again. That is safe because ProductService reserves stock exactly once per order and simply
 // returns the stored result for a repeated message. Runs on every instance; duplicates are harmless for the same reason.
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingOrderSweeper {

    private final OrderRepository orderRepository;
    private final OrderEventPublisher eventPublisher;

    @Value("${orders.pending.retry-after-seconds:60}")
    private long retryAfterSeconds;

    @Scheduled(fixedDelayString = "${orders.pending.sweep-ms:30000}", initialDelayString = "${orders.pending.sweep-ms:30000}")
    public void republishStalePendingOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(retryAfterSeconds);
        List<Long> ids = orderRepository.findIdsByStatusOlderThan(OrderStatus.PENDING, cutoff, PageRequest.of(0, 100));
        for (Long id : ids) {
            try {
                orderRepository.findWithItemsById(id)
                        .filter(order -> order.getStatus() == OrderStatus.PENDING)
                        .ifPresent(order -> {
                            log.warn("order {} is still PENDING after {}s, publishing order.created again", id, retryAfterSeconds);
                            eventPublisher.publishOrderCreated(order);
                        });
            } catch (RuntimeException e) {
                log.warn("could not re-publish order {}: {}", id, e.getMessage());
            }
        }
    }
}