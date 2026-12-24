package com.ecom.AgentService.catalog;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Optional;

// Read-only HTTP client for ProductService. It has no method that changes anything
@Component
public class ProductCatalogClient {

    private static final ParameterizedTypeReference<List<ProductView>> PRODUCT_LIST =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient rest;

    public ProductCatalogClient(RestClient catalogRestClient) {
        this.rest = catalogRestClient;
    }

    public List<ProductView> lookup(String keyword, int limit) {
        return call("lookup", () -> orEmpty(rest.get()
                .uri("/api/product/lookup?keyword={keyword}&size={size}", keyword, limit)
                .retrieve().body(PRODUCT_LIST)));
    }

    public Optional<ProductView> findById(long id) {
        try {
            return Optional.ofNullable(rest.get().uri("/api/product/{id}", id).retrieve().body(ProductView.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new CatalogUnavailableException("ProductService call failed (get product)", e);
        }
    }

    /** status = AVAILABLE | LOW_STOCK | OUT_OF_STOCK | INACTIVE */
    public List<ProductView> byAvailability(String status, int lowStockThreshold, int limit) {
        return call("availability", () -> orEmpty(rest.get()
                .uri("/api/product/availability?status={status}&lowStockThreshold={t}&page=0&size={size}",
                        status, lowStockThreshold, limit)
                .retrieve().body(PRODUCT_LIST)));
    }

    public InventorySummaryView summary(int lowStockThreshold) {
        return call("inventory-summary", () -> rest.get()
                .uri("/api/product/inventory-summary?lowStockThreshold={t}", lowStockThreshold)
                .retrieve().body(InventorySummaryView.class));
    }

    private static List<ProductView> orEmpty(List<ProductView> list) {
        return list == null ? List.of() : list;
    }

    private <T> T call(String what, java.util.function.Supplier<T> action) {
        try {
            return action.get();
        } catch (RestClientException e) {
            throw new CatalogUnavailableException("ProductService call failed (" + what + ")", e);
        }
    }
}