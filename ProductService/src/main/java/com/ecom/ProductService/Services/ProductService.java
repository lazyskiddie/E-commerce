package com.ecom.ProductService.Services;

import com.ecom.ProductService.Models.Product;
import com.ecom.ProductService.Repositories.ProductRepository;
import com.ecom.ProductService.dto.ProductRequest;
import com.ecom.ProductService.dto.ProductResponse;
import com.ecom.ProductService.exception.InsufficientStockException;
import com.ecom.ProductService.exception.ProductNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    // a new product changes the list pages, so drop all cached pages
    @CacheEvict(value = "productPages", allEntries = true)
    public ProductResponse createProduct(ProductRequest productRequest) {
        Product product = new Product();
        updateProductFromRequest(product, productRequest);
        product.setBlockQuantity(productRequest.getBlockQuantity()); // initial stock only; later changes go through adjustStock
        return mapToProductResponse(productRepository.save(product));
    }

    // Evict (not @CachePut): the old code put a single product into the same cache the list used -> type clash
    @Caching(evict = {
            @CacheEvict(value = "product", key = "#id"),
            @CacheEvict(value = "productPages", allEntries = true)
    })
    public ProductResponse updateProduct(Long id, ProductRequest productRequest) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        updateProductFromRequest(product, productRequest);
        return mapToProductResponse(productRepository.save(product));
    }

    @Cacheable(value = "product", key = "#id")
    public ProductResponse getProduct(Long id) {
        return productRepository.findById(id)
                .map(this::mapToProductResponse)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    // old key was "#id" but this method has no "id" parameter -> every call failed with a null cache key
    @Cacheable(value = "productPages", key = "#page + '-' + #size")
    public List<ProductResponse> getAllProducts(Integer page, Integer size) {
        return productRepository.findByActiveTrue(PageRequest.of(page, size))
                .getContent()
                .stream()
                .map(this::mapToProductResponse)
                .toList();
    }

    @Caching(evict = {
            @CacheEvict(value = "product", key = "#id"),
            @CacheEvict(value = "productPages", allEntries = true)
    })
    public void deleteProduct(Long id) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        product.setActive(false); // soft delete
        productRepository.save(product);
    }

    // Atomic +/- stock change (see ProductRepository.adjustStock). Cache is evicted after the DB commit.
    @Caching(evict = {
            @CacheEvict(value = "product", key = "#id"),
            @CacheEvict(value = "productPages", allEntries = true)
    })
    public ProductResponse adjustStock(Long id, int delta) {
        if (productRepository.adjustStock(id, delta) == 0) {
            productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
            throw new InsufficientStockException("Stock of product " + id + " cannot go below zero (delta " + delta + ")");
        }
        return mapToProductResponse(productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id)));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> searchProducts(String keyword) {
        return productRepository.searchProducts(keyword).stream().map(this::mapToProductResponse).toList();
    }

    private void updateProductFromRequest(Product product, ProductRequest r) {
        product.setName(r.getName());
        product.setImageurl(r.getImageurl());
        product.setCategory(r.getCategory());
        product.setPrice(r.getPrice());
        product.setDescription(r.getDescription());
        // blockQuantity is deliberately NOT copied here: a PUT carrying an old stock number used to overwrite
        // reservations made in between. Stock changes only via adjustStock() / InventoryService.
    }

    private ProductResponse mapToProductResponse(Product p) {
        ProductResponse response = new ProductResponse();
        response.setId(p.getId());
        response.setName(p.getName());
        response.setPrice(p.getPrice());
        response.setDescription(p.getDescription());
        response.setCategory(p.getCategory());
        response.setBlockQuantity(p.getBlockQuantity());
        response.setImageurl(p.getImageurl());
        response.setActive(p.getActive());
        return response;
    }
}