package com.titangym.ecommerce.dto.WishlistDTO;

import com.titangym.ecommerce.dto.ProductDTO.ProductResponseDTO;

import java.time.Instant;

public class WishlistItemResponseDTO {
    private Long productId;
    private Instant addedAt;
    private ProductResponseDTO product;

    public WishlistItemResponseDTO() {
    }

    public WishlistItemResponseDTO(Long productId, Instant addedAt, ProductResponseDTO product) {
        this.productId = productId;
        this.addedAt = addedAt;
        this.product = product;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Instant getAddedAt() {
        return addedAt;
    }

    public void setAddedAt(Instant addedAt) {
        this.addedAt = addedAt;
    }

    public ProductResponseDTO getProduct() {
        return product;
    }

    public void setProduct(ProductResponseDTO product) {
        this.product = product;
    }
}
