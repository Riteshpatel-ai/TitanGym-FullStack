package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.model.ProductEntity;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** Category counts over the same {@link Specification} the product list uses, so the two always agree. */
public interface ProductCategoryCounts {

    /**
     * Distinct non-null categories with product counts, sorted by category.
     *
     * @param spec extra condition (for example the gym-only rule); null counts every product
     */
    List<CategoryCountDTO> categoryCounts(Specification<ProductEntity> spec);
}
