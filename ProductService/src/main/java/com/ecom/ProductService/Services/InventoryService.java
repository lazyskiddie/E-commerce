package com.ecom.ProductService.Services;

import com.ecom.ProductService.Models.StockReservation;
import com.ecom.ProductService.Models.StockReservation.Status;
import com.ecom.ProductService.Repositories.ProductRepository;
import com.ecom.ProductService.Repositories.StockReservationRepository;
import com.ecom.ProductService.events.InventoryResultEvent;
import com.ecom.ProductService.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;
    private final TransactionTemplate transactionTemplate;

    // Reserve stock for every item of the order, all-or-nothing, exactly once per order.
    // Safe to call again with the same order (Kafka delivers at-least-once): it just returns the stored result.
    public InventoryResultEvent reserve(OrderCreatedEvent event) {
        Optional<StockReservation> existing = reservationRepository.findById(event.orderId());
        if (existing.isPresent()) {
            return toResult(existing.get());
        }

        StockReservation outcome = transactionTemplate.execute(tx -> {
            for (OrderCreatedEvent.Item item : event.items()) {
                int updated = productRepository.decrementStock(Long.valueOf(item.productId()), item.quantity());
                if (updated == 0) {
                    // undo the decrements we already did for earlier items of this order
                    tx.setRollbackOnly();
                    return new StockReservation(event.orderId(), event.userId(), Status.REJECTED,
                            "Product " + item.productId() + " is out of stock, inactive or does not exist");
                }
            }
            return reservationRepository.save(
                    new StockReservation(event.orderId(), event.userId(), Status.RESERVED, null));
        });

        if (outcome.getStatus() == Status.REJECTED) {
            // the transaction above was rolled back, so remember the rejection in its own transaction
            reservationRepository.save(outcome);
        }
        return toResult(outcome);
    }

    private InventoryResultEvent toResult(StockReservation r) {
        return new InventoryResultEvent(r.getOrderId(), r.getUserId(), r.getStatus() == Status.RESERVED, r.getReason());
    }
}

