package com.ecom.AgentService.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InventorySummaryView(long totalProducts, long inStock, long lowStock, long outOfStock, long inactive,
                                   long totalUnitsInStock, int lowStockThreshold) {
}

