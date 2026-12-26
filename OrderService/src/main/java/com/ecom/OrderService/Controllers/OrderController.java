package com.ecom.OrderService.Controllers;

import com.ecom.OrderService.Services.OrderService;
import com.ecom.OrderService.dto.OrderResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/order")
public class OrderController {

    @Autowired
    private OrderService orderService;

    // Optional header "Idempotency-Key": sending the same key again returns the same order (200) instead of
    // creating another one. Without the header the cart contents act as the key.
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("X-User-ID") String userId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return orderService.createOrder(userId, idempotencyKey)
                .map(result -> ResponseEntity
                        .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                        .body(result.order()))
                .orElseGet(() -> ResponseEntity.badRequest().build());
    }
}
