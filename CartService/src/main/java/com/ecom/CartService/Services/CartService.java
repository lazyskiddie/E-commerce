package com.ecom.CartService.Services;

import com.ecom.CartService.Models.Cart;
import com.ecom.CartService.Models.ProcessedOrder;
import com.ecom.CartService.Repositories.CartRepository;
import com.ecom.CartService.Repositories.ProcessedOrderRepository;
import com.ecom.CartService.client.ProductClient;
import com.ecom.CartService.client.ProductDTO;
import com.ecom.CartService.dto.CartItemRequest;
import com.ecom.CartService.events.OrderStatusEvent;
import com.ecom.CartService.exception.CartException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// NOTE: no class-level @Transactional any more: addToCart makes an HTTP call to ProductService and must not
// hold a database connection while it waits. Each repository write below is its own short transaction.
@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final ProcessedOrderRepository processedOrderRepository;
    private final ProductClient productClient;

    public boolean addToCart(String userId, CartItemRequest request) {
        String productId = request.getProductId();

        // the price and the stock come from ProductService, never from the caller (it used to be a hard-coded 1000.00)
        ProductDTO product = productClient.getProduct(productId);
        if (product == null || !Boolean.TRUE.equals(product.getActive()) || product.getPrice() == null) {
            throw new CartException("Product " + productId + " is not available");
        }

        Cart existing = cartRepository.findByUserIdAndProductId(userId, productId);
        long wanted = (long) request.getQuantity() + (existing == null ? 0 : existing.getQuantity());
        int inStock = product.getBlockQuantity() == null ? 0 : product.getBlockQuantity();
        if (wanted > inStock) {
            // friendly early check only; the real, race-free check is the atomic reservation in ProductService
            throw new CartException("Only " + inStock + " in stock for product " + productId);
        }

        cartRepository.upsert(userId, productId, request.getQuantity(), product.getPrice());
        return true;
    }

    @Transactional
    public boolean deleteItemFromCart(String userId, String productId) {
        Cart cartItem = cartRepository.findByUserIdAndProductId(userId, productId);
        if (cartItem != null) {
            cartRepository.delete(cartItem);
            return true;
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<Cart> getCart(String userId) {
        return cartRepository.findByUserId(userId);
    }

    @Transactional
    public void clearCart(String userId) {
        cartRepository.deleteByUserId(userId);
    }

     // Order CONFIRMED: remove only what was ordered (anything the user added after checkout stays),
     // exactly once per order. If two deliveries race, the second one violates the primary key of
     // processed_orders, rolls back as a whole and is skipped on retry.
    @Transactional
    public void applyConfirmedOrder(OrderStatusEvent event) {
        if (processedOrderRepository.existsById(event.orderId())) {
            log.info("order {} already applied to the cart, skipping duplicate", event.orderId());
            return;
        }
        processedOrderRepository.save(new ProcessedOrder(event.orderId()));

        if (event.items() == null) {            // event from an older OrderService: fall back to the old behaviour
            cartRepository.deleteByUserId(event.userId());
            return;
        }
        for (OrderStatusEvent.Item item : event.items()) {
            if (item.productId() == null || item.quantity() == null || item.quantity() <= 0) {
                continue;
            }
            cartRepository.removeIfFullyOrdered(event.userId(), item.productId(), item.quantity());
            cartRepository.reduceQuantity(event.userId(), item.productId(), item.quantity());
        }
    }
}
