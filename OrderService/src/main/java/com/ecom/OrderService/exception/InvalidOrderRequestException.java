package com.ecom.OrderService.exception;

// The request or the cart it refers to cannot be turned into a valid order.
public class InvalidOrderRequestException extends RuntimeException {
    public InvalidOrderRequestException(String message) {
        super(message);
    }
}
