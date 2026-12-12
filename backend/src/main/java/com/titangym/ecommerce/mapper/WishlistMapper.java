package com.titangym.ecommerce.mapper;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;
import com.titangym.ecommerce.dto.WishlistDTO.WishlistItemResponseDTO;
import com.titangym.ecommerce.model.WishlistItemEntity;
import com.titangym.ecommerce.service.PriceConverter;
import org.springframework.stereotype.Component;

@Component
public class WishlistMapper {

    private final ProductMapper productMapper;

    public WishlistMapper(ProductMapper productMapper) {
        this.productMapper = productMapper;
    }

    /**
     * Maps a wishlist row; the product price is shown in INR like the catalog (D-005).
     */
    public WishlistItemResponseDTO mapToDTO(WishlistItemEntity entity) {
        ProductResponseDTO product = productMapper.mapToDTO(entity.getProduct());
        product.setPrice(PriceConverter.toINR(product.getPrice()));
        return new WishlistItemResponseDTO(product.getId(), entity.getCreatedAt(), product);
    }
}
