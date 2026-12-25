package com.ecom.AgentService.tools;

import java.math.BigDecimal;

// What the model sees for one product. status / purchasable / quantity are computed in code, not by the model
public record ProductInfo(Long id, String name, String category, BigDecimal price,
                          int quantity, String status, boolean purchasable) {
}
