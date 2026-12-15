package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductRequestDTO;
import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.exception.BadRequestException;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.CartItemRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.ProductReviewRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

@Service
public class ProductService {
    /**
     * Product repository
     */
    private final ProductRepository productRepository;

    /**
     *
     */
    private final CartItemRepository cartItemRepository;

    /**
     * Product Mapper
     */
    private final ProductMapper productMapper;

    private final ProductEnricher productEnricher;
    private final WishlistItemRepository wishlistItemRepository;
    private final ProductReviewRepository productReviewRepository;

    /**
     * Owner decision: the store lists only gym products ({@code app.catalog.gym-only}, default true). Applies to the
     * list, search and category counts; lookups by id (product page, cart, orders, wishlist, admin) are not filtered.
     */
    private final boolean gymOnly;

    private static final int MAX_PAGE_SIZE = 100;

    /**
     * Constructor
     */
    @Autowired
    public ProductService(ProductRepository productRepository, CartItemRepository cartItemRepository, ProductMapper productMapper,
                          ProductEnricher productEnricher, WishlistItemRepository wishlistItemRepository,
                          ProductReviewRepository productReviewRepository,
                          @Value("${app.catalog.gym-only:true}") boolean gymOnly) {
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
        this.productMapper = productMapper;
        this.productEnricher = productEnricher;
        this.wishlistItemRepository = wishlistItemRepository;
        this.productReviewRepository = productReviewRepository;
        this.gymOnly = gymOnly;
    }

    /**
     * One page of products matching the filter, each with rating, review count and the caller's wishlist flag.
     *
     * @param userId the caller (for {@code wishlisted}); may be null
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getAllProducts(int page, int size, ProductFilter filter, Long userId) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or more.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        Pageable pageable = PageRequest.of(page, size, filter.sort().sort());
        Page<ProductEntity> products = productRepository.findAll(listed(ProductSpecifications.matching(filter)), pageable);

        List<ProductResponseDTO> productResponseDTO = toDtos(products.getContent(), userId);
        Map<String, Object> response = new HashMap<>();
        response.put("products", productResponseDTO);
        response.put("currentPage", products.getNumber());
        response.put("totalItems", products.getTotalElements());
        response.put("totalPages", products.getTotalPages());

        return response;
    }

    /** Distinct categories with product counts, sorted by category. */
    @Transactional(readOnly = true)
    public List<CategoryCountDTO> getCategories() {
        return productRepository.categoryCounts(listed(null));
    }

    /** Adds the gym-only rule when it is on; {@code base} may be null (no other condition). */
    private Specification<ProductEntity> listed(Specification<ProductEntity> base) {
        if (!gymOnly) {
            return base;
        }
        return base == null ? ProductSpecifications.gymRelevant() : base.and(ProductSpecifications.gymRelevant());
    }

    /**
     * Add a product
     */
    public ProductResponseDTO addProduct(ProductRequestDTO product) {
        // Convert ProductRequestDTO to ProductEntity
        return toDtos(List.of(productRepository.save(productMapper.mapToEntity(product))), null).get(0);
    }

    /**
     * Update a product
     */
    public ProductResponseDTO updateProduct(Long id, ProductRequestDTO product) {
        // Check if the product exists
        ProductEntity existing = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        // Update fields manually
        existing.setName(product.getName());
        existing.setDescription(product.getDescription());
        existing.setPrice(product.getPrice());
        existing.setQuantity(product.getQuantity());
        existing.setCategory(product.getCategory());
        existing.setImageUrl(product.getImageUrl());
        return toDtos(List.of(productRepository.save(existing)), null).get(0);
    }

    /**
     * Delete a product
     */
    @Transactional
    public void deleteProduct(Long id) {
        // Check if the product exists
        ProductEntity existing = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        // Check if the product is in any cart
        cartItemRepository.deleteByProductId(id);
        wishlistItemRepository.deleteAllByProductId(id);
        productReviewRepository.deleteAllByProductId(id);

        productRepository.delete(existing);

    }

    /**
     * Get a product by id
     */
    @Transactional(readOnly = true)
    public ProductResponseDTO getProductById(Long id, Long userId) {
        // Check if the product exists
        ProductEntity existing = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return toDtos(List.of(existing), userId).get(0);
    }

    private List<ProductResponseDTO> toDtos(List<ProductEntity> products, Long userId) {
        List<ProductResponseDTO> dtos = products.stream().map(productMapper::mapToDTO).toList();
        productEnricher.enrich(dtos, userId);
        return dtos;
    }

}
