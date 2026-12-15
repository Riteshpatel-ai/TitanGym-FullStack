package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.dto.ProductDTO.CategoryCountDTO;
import com.titangym.ecommerce.model.ProductEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** Spring Data fragment for {@link ProductCategoryCounts}; one grouped query, values bound as parameters. */
class ProductCategoryCountsImpl implements ProductCategoryCounts {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<CategoryCountDTO> categoryCounts(Specification<ProductEntity> spec) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<CategoryCountDTO> query = cb.createQuery(CategoryCountDTO.class);
        Root<ProductEntity> product = query.from(ProductEntity.class);
        Expression<String> category = product.get("category");

        Predicate where = cb.isNotNull(category);
        if (spec != null) {
            Predicate extra = spec.toPredicate(product, query, cb);
            if (extra != null) {
                where = cb.and(where, extra);
            }
        }
        query.select(cb.construct(CategoryCountDTO.class, category, cb.count(product)))
                .where(where)
                .groupBy(category)
                .orderBy(cb.asc(category));
        return entityManager.createQuery(query).getResultList();
    }
}
