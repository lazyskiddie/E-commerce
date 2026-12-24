package com.ecom.AgentService.catalog;

// Turns (active, quantity) into a status in plain code. The model never decides or calculates a status or a
// number - it only phrases what the tools return. Must match the SQL in ProductRepository:
// INACTIVE     active = false
// OUT_OF_STOCK active and quantity is null or <= 0
// LOW_STOCK    active and 1 .. threshold
// IN_STOCK     active and quantity > threshold
public final class StockClassifier {

    private StockClassifier() {
    }

    public static StockStatus classify(Boolean active, Integer quantity, int lowStockThreshold) {
        if (!Boolean.TRUE.equals(active)) {
            return StockStatus.INACTIVE;
        }
        int units = quantity == null ? 0 : quantity;
        if (units <= 0) {
            return StockStatus.OUT_OF_STOCK;
        }
        if (units <= lowStockThreshold) {
            return StockStatus.LOW_STOCK;
        }
        return StockStatus.IN_STOCK;
    }

    /** can a customer buy it right now? */
    public static boolean isPurchasable(StockStatus status) {
        return status == StockStatus.IN_STOCK || status == StockStatus.LOW_STOCK;
    }
}