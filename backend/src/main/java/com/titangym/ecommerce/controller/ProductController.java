package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductRequestDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.ProductFilter;
import com.titangym.ecommerce.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {


    /**
     * Product repository
     */
    private ProductService productService;

    /**
     * Constructor
     */
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Get all products
     */
    @GetMapping
    public Map<String, Object> getAllProducts(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort
    ) {
        ProductFilter filter = ProductFilter.of(search, category, minPrice, maxPrice, sort);
        return productService.getAllProducts(page, size, filter, userId(principal));
    }

    /**
     * Distinct categories with product counts
     */
    @GetMapping("/categories")
    public List<CategoryCountDTO> getCategories() {
        return productService.getCategories();
    }

    /**
     * Add a product
     */
    @PostMapping
    public ProductResponseDTO addProduct(@Valid @RequestBody ProductRequestDTO product) {
        return productService.addProduct(product);
    }

    /**
     * Get a product by id
     */
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> getProductById(@AuthenticationPrincipal UserPrincipal principal,
                                                             @PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id, userId(principal)));

    }

    /**
     * Update a product
     */
    @PutMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> updatedProduct(@PathVariable Long id, @Valid @RequestBody ProductRequestDTO product) {
        return ResponseEntity.ok(productService.updateProduct(id, product));

    }

    /**
     * Delete a product
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    private static Long userId(UserPrincipal principal) {
        return principal == null ? null : principal.getUser().getId();
    }
}
