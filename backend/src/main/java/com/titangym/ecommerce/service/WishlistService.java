package com.titangym.ecommerce.service;

import com.titangym.ecommerce.dto.WishlistDTO.WishlistItemResponseDTO;
import com.titangym.ecommerce.exception.ResourceNotFoundException;
import com.titangym.ecommerce.mapper.WishlistMapper;
import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.repository.UserRepository;
import com.titangym.ecommerce.repository.WishlistItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class WishlistService {

    private static final Logger log = LoggerFactory.getLogger(WishlistService.class);

    private final WishlistItemRepository wishlistItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final WishlistMapper wishlistMapper;

    public WishlistService(WishlistItemRepository wishlistItemRepository, ProductRepository productRepository,
                           UserRepository userRepository, WishlistMapper wishlistMapper) {
        this.wishlistItemRepository = wishlistItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.wishlistMapper = wishlistMapper;
    }

    /**
     * The user's wishlist, newest first, gym products only.
     */
    @Transactional(readOnly = true)
    public List<WishlistItemResponseDTO> list(Long userId) {
        return wishlistItemRepository.findAllByUserIdNewestFirst(userId).stream()
                .filter(item -> GymCatalogPolicy.isGymRelevant(item.getProduct()))
                .map(wishlistMapper::mapToDTO)
                .toList();
    }

    /**
     * Saves a product to the user's wishlist; idempotent. Deliberately not @Transactional: a failed insert
     * (unique constraint hit by a concurrent request) must not mark a surrounding transaction rollback-only,
     * so the existing row can be re-read and returned.
     */
    public WishlistItemResponseDTO add(Long userId, Long productId) {
        ProductEntity product = productRepository.findById(productId)
                .filter(GymCatalogPolicy::isGymRelevant)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Optional<WishlistItemEntity> existing = wishlistItemRepository.findByUserIdAndProductId(userId, productId);
        if (existing.isPresent()) {
            return wishlistMapper.mapToDTO(existing.get());
        }

        WishlistItemEntity item = new WishlistItemEntity(userRepository.getReferenceById(userId), product);
        WishlistItemEntity saved;
        try {
            saved = wishlistItemRepository.saveAndFlush(item);
        } catch (DataIntegrityViolationException ex) {
            // Another request saved the same product first: return that row.
            Optional<WishlistItemEntity> winner = wishlistItemRepository.findByUserIdAndProductId(userId, productId);
            if (winner.isPresent()) {
                saved = winner.get();
            } else if (!productRepository.existsById(productId)) {
                // The product was deleted between the check and the insert (FK violation): same as unknown product.
                throw new ResourceNotFoundException("Product not found");
            } else {
                log.warn("wishlist_add_failed userId={} productId={}", userId, productId);
                throw ex;
            }
        }
        return wishlistMapper.mapToDTO(saved);
    }

    /**
     * Removes a product from the user's wishlist; removing a product that is not saved is not an error.
     */
    @Transactional
    public void remove(Long userId, Long productId) {
        wishlistItemRepository.deleteByUserIdAndProductId(userId, productId);
    }
}
