package com.ecom.CartService.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CartItemRequest {

    // canonical numeric id only ("7", not "007" or "abc"): the id is a Long in ProductService, and a second spelling
    // of the same product would otherwise become a second cart row.
    @NotNull(message = "productId is required")
    @Pattern(regexp = "[1-9][0-9]{0,17}", message = "productId must be a positive number")
    private String productId;

    // negative quantities used to INCREASE stock and produce negative order totals
    @NotNull(message = "quantity is required")
    @Min(value = 1, message = "quantity must be at least 1")
    @Max(value = 1000, message = "quantity must be at most 1000")
    private Integer quantity;
}