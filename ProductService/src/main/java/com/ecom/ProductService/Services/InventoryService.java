package com.ecom.ProductService.Services;

import com.ecom.ProductService.Models.StockReservation;
import com.ecom.ProductService.Models.StockReservation.Status;
import com.ecom.ProductService.Repositories.ProductRepository;
import com.ecom.ProductService.Repositories.StockReservationRepository;
import com.ecom.ProductService.events.InventoryResultEvent;
import com.ecom.ProductService.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;
    private final TransactionTemplate transactionTemplate;
    private final CacheManager cacheManager;

    // Reserve stock for every item of the order, all-or-nothing, exactly once per order.
    // Safe to call again with the same order (Kafka delivers at-least-once): it just returns the stored result.
    //
    // Hardening compared to the first version:
    //  * bad data (non-numeric id, quantity <= 0, empty order) is REJECTED instead of throwing, so one poison
    //    message can no longer leave an order PENDING forever;
    //  * lines are merged per product and processed in ascending productId order, so two orders can never
    //    lock the same rows in opposite order (that produced "Deadlock found" in testing);
    //  * if two consumers race on the same order, the loser hits the reservation primary key (plain INSERT, never
    //    a merge/overwrite), rolls back its decrements and returns the winner's stored result;
    //  * the cached product (which contains the stock) is evicted after a successful commit.
    public InventoryResultEvent reserve(OrderCreatedEvent event) {
        Optional<StockReservation> existing = reservationRepository.findById(event.orderId());
        if (existing.isPresent()) {
            return toResult(existing.get());
        }

        Map<Long, Integer> lines = new TreeMap<>(); // TreeMap = sorted by productId = one global lock order
        String problem = collectLines(event, lines);
        if (problem != null) {
            return toResult(saveRejection(newReservation(event, Status.REJECTED, problem)));
        }

        StockReservation outcome;
        try {
            outcome = transactionTemplate.execute(tx -> {
                for (Map.Entry<Long, Integer> line : lines.entrySet()) {
                    int updated = productRepository.decrementStock(line.getKey(), line.getValue());
                    if (updated == 0) {
                        // undo the decrements already done for earlier lines of this order
                        tx.setRollbackOnly();
                        return newReservation(event, Status.REJECTED,
                                "Product " + line.getKey() + " is out of stock, inactive or does not exist");
                    }
                }
                reservationRepository.insertReserved(event.orderId(), event.userId()); // duplicate key => rollback
                return newReservation(event, Status.RESERVED, null);
            });
        } catch (DataIntegrityViolationException e) {
            // another consumer reserved the same order at the same moment; our transaction was rolled back
            return reservationRepository.findById(event.orderId()).map(this::toResult).orElseThrow(() -> e);
        }

        if (outcome.getStatus() == Status.REJECTED) {
            // the transaction above was rolled back, so remember the rejection in its own transaction
            return toResult(saveRejection(outcome));
        }
        evictCaches(lines.keySet());
        return toResult(outcome);
    }

    // returns null when valid, otherwise the reason the whole order must be rejected
    private String collectLines(OrderCreatedEvent event, Map<Long, Integer> lines) {
        if (event.items() == null || event.items().isEmpty()) {
            return "Order has no items";
        }
        Map<Long, Long> totals = new TreeMap<>();
        for (OrderCreatedEvent.Item item : event.items()) {
            if (item == null || item.productId() == null || item.quantity() == null || item.quantity() <= 0) {
                return "Invalid item: a product id and a quantity of at least 1 are required";
            }
            long productId;
            try {
                productId = Long.parseLong(item.productId().trim());
            } catch (NumberFormatException e) {
                return "Invalid product id '" + item.productId() + "'";
            }
            totals.merge(productId, (long) item.quantity(), Long::sum);
        }
        for (Map.Entry<Long, Long> e : totals.entrySet()) {
            if (e.getValue() > Integer.MAX_VALUE) {
                return "Quantity too large for product " + e.getKey();
            }
            lines.put(e.getKey(), e.getValue().intValue());
        }
        return null;
    }

    private StockReservation newReservation(OrderCreatedEvent event, Status status, String reason) {
        if (reason != null && reason.length() > 250) {
            reason = reason.substring(0, 250);
        }
        return new StockReservation(event.orderId(), event.userId(), status, reason);
    }

    // Insert-if-absent, then read back what is really stored: if another consumer reserved this very order
    // in the meantime, its RESERVED row is returned and is never overwritten by our rejection.
    private StockReservation saveRejection(StockReservation rejection) {
        reservationRepository.insertRejectedIfAbsent(rejection.getOrderId(), rejection.getUserId(), rejection.getReason());
        return reservationRepository.findById(rejection.getOrderId()).orElse(rejection);
    }

    // Stock lives inside the cached ProductResponse, so it must be dropped once the DB changed.
    // A Redis outage must not fail the reservation (the entry expires after 10 minutes anyway).
    private void evictCaches(Collection<Long> productIds) {
        try {
            Cache product = cacheManager.getCache("product");
            if (product != null) {
                productIds.forEach(product::evict);
            }
            Cache pages = cacheManager.getCache("productPages");
            if (pages != null) {
                pages.clear();
            }
        } catch (RuntimeException e) {
            log.warn("Could not evict product cache after reservation: {}", e.getMessage());
        }
    }

    private InventoryResultEvent toResult(StockReservation r) {
        return new InventoryResultEvent(r.getOrderId(), r.getUserId(), r.getStatus() == Status.RESERVED, r.getReason());
    }
}