package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.model.ProductEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductEntity, Long>, JpaSpecificationExecutor<ProductEntity>,
        ProductCategoryCounts {

    Optional<ProductEntity> findById(Long productId);

    boolean existsByName(String name);

    /** Loads the product with a row lock (SELECT ... FOR UPDATE) for the rest of the transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProductEntity p where p.id = :id")
    Optional<ProductEntity> findByIdForUpdate(@Param("id") Long id);

    /** Distinct categories with how many products each has, sorted by category. */
    @Query("select new com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO(p.category, count(p)) "
            + "from ProductEntity p where p.category is not null group by p.category order by p.category")
    List<CategoryCountDTO> countByCategory();
}
