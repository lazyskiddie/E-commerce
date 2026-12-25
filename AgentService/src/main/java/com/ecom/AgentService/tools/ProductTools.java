package com.ecom.AgentService.tools;

import com.ecom.AgentService.catalog.CatalogUnavailableException;
import com.ecom.AgentService.catalog.InventorySummaryView;
import com.ecom.AgentService.catalog.ProductCatalogClient;
import com.ecom.AgentService.catalog.ProductView;
import com.ecom.AgentService.catalog.StockClassifier;
import com.ecom.AgentService.catalog.StockStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;

// The only things the AI agent can do. All four are READ-ONLY: there is no tool that creates an order, changes
// stock or edits a product, so even a successful prompt injection cannot change data.
// Arguments come from the model, so they are validated here before anything is sent to ProductService.
@Component
public class ProductTools {

    private static final Logger log = LoggerFactory.getLogger(ProductTools.class);
    private static final Set<String> STATUSES = Set.of("AVAILABLE", "LOW_STOCK", "OUT_OF_STOCK", "INACTIVE");
    private static final int MAX_KEYWORD_LENGTH = 100;

    private final ProductCatalogClient catalog;
    private final int lowStockThreshold;

    public ProductTools(ProductCatalogClient catalog,
                        @Value("${agent.low-stock-threshold:5}") int lowStockThreshold) {
        this.catalog = catalog;
        this.lowStockThreshold = lowStockThreshold;
    }

    @Tool(description = "Search products by name, category or description keyword (e.g. 'headphones'). "
            + "Finds products even when they are out of stock or no longer sold; each result has its quantity "
            + "and status. Use this first when the customer names a product or a kind of product.")
    public Object searchProducts(
            @ToolParam(description = "A single product name or category keyword, e.g. 'laptop'") String keyword) {
        log.info("tool searchProducts keyword='{}'", keyword);
        if (keyword == null || keyword.isBlank()) {
            return new ToolError("keyword must not be empty");
        }
        String clean = keyword.trim();
        if (clean.length() > MAX_KEYWORD_LENGTH) {
            return new ToolError("keyword is too long (max " + MAX_KEYWORD_LENGTH + " characters)");
        }
        try {
            return toInfos(catalog.lookup(clean, 10));
        } catch (CatalogUnavailableException e) {
            return unavailable(e);
        }
    }

    @Tool(description = "Get one product by its numeric id: exact quantity in stock and status. "
            + "Use it when the customer gives a product id or after searchProducts returned an id.")
    public Object getProductById(@ToolParam(description = "Numeric product id") Long productId) {
        log.info("tool getProductById id={}", productId);
        if (productId == null || productId <= 0) {
            return new ToolError("productId must be a positive number");
        }
        try {
            return catalog.findById(productId)
                    .<Object>map(this::toInfo)
                    .orElseGet(() -> new ToolError("No product with id " + productId));
        } catch (CatalogUnavailableException e) {
            return unavailable(e);
        }
    }

    @Tool(description = "List products by availability status. status must be one of: "
            + "AVAILABLE (can be bought now), LOW_STOCK (few units left), OUT_OF_STOCK, INACTIVE (no longer sold). "
            + "Returns at most 'limit' products. For HOW MANY products are in a status, use getInventorySummary instead.")
    public Object listProductsByStatus(
            @ToolParam(description = "AVAILABLE, LOW_STOCK, OUT_OF_STOCK or INACTIVE") String status,
            @ToolParam(description = "Maximum number of products to return, 1 to 20", required = false) Integer limit) {
        log.info("tool listProductsByStatus status={} limit={}", status, limit);
        String wanted = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(wanted)) {
            return new ToolError("status must be one of " + STATUSES);
        }
        int size = limit == null ? 10 : Math.max(1, Math.min(limit, 20));
        try {
            return toInfos(catalog.byAvailability(wanted, lowStockThreshold, size));
        } catch (CatalogUnavailableException e) {
            return unavailable(e);
        }
    }

    @Tool(description = "Whole-catalogue numbers: how many products are in stock, low on stock, out of stock or "
            + "inactive, and the total units in stock. Use it for any 'how many' question about the catalogue. "
            + "Never add up lists yourself.")
    public Object getInventorySummary() {
        log.info("tool getInventorySummary");
        try {
            InventorySummaryView s = catalog.summary(lowStockThreshold);
            return s;
        } catch (CatalogUnavailableException e) {
            return unavailable(e);
        }
    }

    private List<ProductInfo> toInfos(List<ProductView> products) {
        return products.stream().map(this::toInfo).toList();
    }

    private ProductInfo toInfo(ProductView p) {
        StockStatus status = StockClassifier.classify(p.active(), p.blockQuantity(), lowStockThreshold);
        int quantity = p.blockQuantity() == null ? 0 : Math.max(0, p.blockQuantity());
        return new ProductInfo(p.id(), p.name(), p.category(), p.price(), quantity,
                status.name(), StockClassifier.isPurchasable(status));
    }

    private ToolError unavailable(CatalogUnavailableException e) {
        log.warn("catalogue unavailable: {}", e.getMessage());
        // no URL, no stack trace: this text goes to the model and possibly to the customer
        return new ToolError("The product catalogue is temporarily unavailable, please try again shortly");
    }
}
