package com.ecom.AgentService.catalog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockClassifierTest {

    @Test
    void inactiveWinsOverQuantity() {
        assertEquals(StockStatus.INACTIVE, StockClassifier.classify(false, 100, 5));
        assertEquals(StockStatus.INACTIVE, StockClassifier.classify(null, 100, 5));
    }

    @Test
    void zeroOrUnknownQuantityIsOutOfStock() {
        assertEquals(StockStatus.OUT_OF_STOCK, StockClassifier.classify(true, 0, 5));
        assertEquals(StockStatus.OUT_OF_STOCK, StockClassifier.classify(true, null, 5));
        assertEquals(StockStatus.OUT_OF_STOCK, StockClassifier.classify(true, -3, 5));
    }

    @Test
    void thresholdBoundaries() {
        assertEquals(StockStatus.LOW_STOCK, StockClassifier.classify(true, 1, 5));
        assertEquals(StockStatus.LOW_STOCK, StockClassifier.classify(true, 5, 5));   // threshold itself is still low
        assertEquals(StockStatus.IN_STOCK, StockClassifier.classify(true, 6, 5));
    }

    @Test
    void onlyInStockAndLowStockCanBeBought() {
        assertTrue(StockClassifier.isPurchasable(StockStatus.IN_STOCK));
        assertTrue(StockClassifier.isPurchasable(StockStatus.LOW_STOCK));
        assertFalse(StockClassifier.isPurchasable(StockStatus.OUT_OF_STOCK));
        assertFalse(StockClassifier.isPurchasable(StockStatus.INACTIVE));
    }
}

