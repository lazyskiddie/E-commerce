package com.ecom.OrderService.Services;

import com.ecom.OrderService.Kafka.OrderEventPublisher;
import com.ecom.OrderService.Models.Order;
import com.ecom.OrderService.Models.OrderItem;
import com.ecom.OrderService.Models.OrderStatus;
import com.ecom.OrderService.Repositories.OrderRepository;
import com.ecom.OrderService.client.CartClient;
import com.ecom.OrderService.dto.CartItemDTO;
import com.ecom.OrderService.dto.OrderItemDTO;
import com.ecom.OrderService.dto.OrderResponse;
import com.ecom.OrderService.events.InventoryResultEvent;
import com.ecom.OrderService.exception.InvalidOrderRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final String AUTO_KEY_PREFIX = "a:";
    private static final String CLIENT_KEY_PREFIX = "c:";
    private static final int MAX_CLIENT_KEY_LENGTH = 90;

    private final OrderRepository orderRepository;
    private final CartClient cartClient;
    private final OrderEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;

    // order = the order; created = false when this call only returned an order that already existed
    public record CreateResult(OrderResponse order, boolean created) {
    }

    /**
     * Step 1 of the order saga: store the order as PENDING and announce it on Kafka.
     * ProductService reserves the stock and answers on "inventory.result" (see handleInventoryResult).
     * The HTTP call to CartService is made outside the DB transaction on purpose.
     *
     * Idempotent: the same (user, key) always yields the same order. The key is the client's "Idempotency-Key"
     * header, or - when the client sends none - a fingerprint of the exact cart contents. So a double click, a
     * retry after a timeout or two parallel requests create ONE order (the unique index decides the race).
     */
    public Optional<CreateResult> createOrder(String userId, String clientKey) {
        List<CartItemDTO> cart = cartClient.getCart(userId);
        if (cart == null || cart.isEmpty()) {
            return Optional.empty();
        }
        validateCart(cart);

        String key = buildKey(clientKey, cart);
        Optional<Order> existing = orderRepository.findByUserIdAndIdempotencyKey(userId, key);
        if (existing.isPresent()) {
            return Optional.of(new CreateResult(toResponse(existing.get()), false));
        }

        BigDecimal totalPrice = cart.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = new Order();
        order.setUserId(userId);
        order.setIdempotencyKey(key);
        order.setStatus(OrderStatus.PENDING); // CONFIRMED only after stock is really reserved
        order.setTotalAmount(totalPrice);
        // must be a mutable list: the collection is managed by Hibernate (orphanRemoval = true)
        order.setItems(cart.stream()
                .map(item -> new OrderItem(null, item.getProductId(), item.getQuantity(), item.getPrice(), order))
                .collect(Collectors.toCollection(ArrayList::new)));

        Order saved;
        try {
            saved = transactionTemplate.execute(tx -> orderRepository.save(order));
        } catch (DataIntegrityViolationException e) {
            // a parallel request with the same key won the race on uk_orders_user_idem: return its order
            Optional<Order> winner = orderRepository.findByUserIdAndIdempotencyKey(userId, key);
            if (winner.isPresent()) {
                return Optional.of(new CreateResult(toResponse(winner.get()), false));
            }
            throw e;
        }

        // sent only after the DB commit, so consumers can never see an order that does not exist yet.
        // If the broker is down the order simply stays PENDING and PendingOrderSweeper publishes it later.
        try {
            eventPublisher.publishOrderCreated(saved);
        } catch (RuntimeException e) {
            log.warn("order {} saved but order.created could not be published now, the sweeper will retry: {}",
                    saved.getId(), e.getMessage());
        }
        return Optional.of(new CreateResult(toResponse(saved), true));
    }

    // Step 2 of the saga: ProductService told us whether the stock could be reserved.
    public void handleInventoryResult(InventoryResultEvent event) {
        OrderStatus target = event.success() ? OrderStatus.CONFIRMED : OrderStatus.CANCELLED;

        Order updated = transactionTemplate.execute(tx -> {
            // items are loaded here because the status event (built after the transaction) contains them
            Order order = orderRepository.findWithItemsById(event.orderId()).orElse(null);
            if (order == null) {
                log.warn("inventory.result for unknown order {}", event.orderId());
                return null;
            }
            if (order.getStatus() == OrderStatus.PENDING) {
                order.setStatus(target);
                if (target == OrderStatus.CANCELLED && order.getIdempotencyKey() != null
                        && order.getIdempotencyKey().startsWith(AUTO_KEY_PREFIX)) {
                    // release the automatic key so the customer can retry the same cart after a rejection
                    order.setIdempotencyKey(null);
                }
                return orderRepository.save(order);   // @Version: a concurrent duplicate fails here and is retried
            }
            // duplicate delivery: same outcome again is fine (re-announce it), a conflicting one is ignored
            return order.getStatus() == target ? order : null;
        });

        if (updated != null) {
            eventPublisher.publishOrderStatus(updated); // throws on failure -> redelivery -> announced again
        }
    }

    public Optional<OrderResponse> getOrder(String userId, Long orderId) {
        return orderRepository.findByIdAndUserId(orderId, userId).map(this::toResponse);
    }

    public List<OrderResponse> getOrders(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
    }

    // Never trust the cart blindly: a bad line must fail the request, not become a negative-total order.
    private void validateCart(List<CartItemDTO> cart) {
        for (CartItemDTO item : cart) {
            if (item.getProductId() == null || item.getQuantity() == null || item.getQuantity() <= 0
                    || item.getPrice() == null || item.getPrice().signum() < 0) {
                throw new InvalidOrderRequestException(
                        "Cart contains an invalid line (product " + item.getProductId() + "), cannot create the order");
            }
        }
    }

    private String buildKey(String clientKey, List<CartItemDTO> cart) {
        if (clientKey != null && !clientKey.isBlank()) {
            String trimmed = clientKey.trim();
            if (trimmed.length() > MAX_CLIENT_KEY_LENGTH) {
                throw new InvalidOrderRequestException("Idempotency-Key must be at most " + MAX_CLIENT_KEY_LENGTH + " characters");
            }
            return CLIENT_KEY_PREFIX + trimmed;
        }
        String fingerprint = cart.stream()
                .sorted(Comparator.comparing(CartItemDTO::getProductId))
                .map(i -> i.getId() + ":" + i.getProductId() + ":" + i.getQuantity() + ":" + i.getPrice().toPlainString())
                .collect(Collectors.joining("|"));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(fingerprint.getBytes(StandardCharsets.UTF_8));
            return AUTO_KEY_PREFIX + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 is always present
        }
    }

    private OrderResponse toResponse(Order order) {
        OrderResponse response = new OrderResponse();
        response.setId(order.getId());
        response.setTotalAmount(order.getTotalAmount());
        response.setStatus(order.getStatus());
        response.setCreatedAt(order.getCreatedAt());
        response.setItems(order.getItems().stream().map(oi -> {
            OrderItemDTO dto = new OrderItemDTO();
            dto.setId(oi.getId());
            dto.setProductId(oi.getProductId());
            dto.setQuantity(oi.getQuantity());
            dto.setPrice(oi.getPrice());
            return dto;
        }).toList());
        return response;
    }
}