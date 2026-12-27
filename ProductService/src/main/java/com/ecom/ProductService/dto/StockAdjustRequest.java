package com.ecom.ProductService.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Relative stock change: +50 = goods received, -3 = write-off. Applied atomically in the database.
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockAdjustRequest {
    @NotNull(message = "delta is required")
    @Min(value = -1_000_000, message = "delta is too small")
    @Max(value = 1_000_000, message = "delta is too large")
    private Integer delta;
}