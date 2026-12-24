package com.ecom.AgentService.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

// What ProductService returns (only the fields the agent needs). The description is deliberately NOT mapped:
// merchants write it, so it is untrusted text and must never reach the model as an instruction channel.
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductView(Long id, String name, String category, BigDecimal price, Integer blockQuantity, Boolean active) {
}
