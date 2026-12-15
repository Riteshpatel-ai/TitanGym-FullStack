package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.exception.NotFoundException;
import com.titangym.ecommerce.mapper.ProductMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/** The caller's saved products. Add and remove are idempotent. */
@Service
public class WishlistService {

    static final String PRODUCT_NOT_FOUND = "Product not found.";

    private final WishlistItemRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductEnricher productEnricher;
    private final Clock clock;

    public WishlistService(WishlistItemRepository wishlistRepository, ProductRepository productRepository,
                           ProductMapper productMapper, ProductEnricher productEnricher, Clock clock) {
        this.wishlistRepository = wishlistRepository;
        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.productEnricher = productEnricher;
        this.clock = clock;
    }

    /** Saved products, newest first. */
    @Transactional(readOnly = true)
    public List<ProductResponseDTO> list(Long userId) {
        List<ProductResponseDTO> products = wishlistRepository.findByUserIdNewestFirst(userId).stream()
                .map(WishlistItemEntity::getProduct)
                .map(productMapper::mapToDTO)
                .toList();
        productEnricher.enrich(products, userId);
        return products;
    }

    /**
     * Saves the product; does nothing when it is already saved. Not transactional on purpose: the insert runs in
     * its own transaction, so a concurrent duplicate (unique user+product) can be ignored.
     *
     * @throws NotFoundException when the product does not exist
     */
    public void add(Long userId, Long productId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException(PRODUCT_NOT_FOUND));
        if (wishlistRepository.existsByUserIdAndProductId(userId, productId)) {
            return;
        }
        try {
            wishlistRepository.saveAndFlush(new WishlistItemEntity(userId, product, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            // A concurrent request saved the same product first: the result is the same.
        }
    }

    /** Removes the product; does nothing when it is not saved. */
    @Transactional
    public void remove(Long userId, Long productId) {
        wishlistRepository.deleteByUserIdAndProductId(userId, productId);
    }
}
