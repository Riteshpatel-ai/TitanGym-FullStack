package com.titangym.ecommerce.service;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.model.ProductReviewEntity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds the product list query from a {@link ProductFilter}. All values are bound as parameters. */
public final class ProductSpecifications {

    private static final char ESCAPE = '\\';

    private ProductSpecifications() {
    }

    public static Specification<ProductEntity> matching(ProductFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.search() != null) {
                String pattern = "%" + escapeLike(filter.search().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, ESCAPE),
                        cb.like(cb.lower(root.get("description")), pattern, ESCAPE),
                        cb.like(cb.lower(root.get("category")), pattern, ESCAPE)));
            }
            if (filter.category() != null) {
                predicates.add(cb.equal(cb.lower(root.get("category")), filter.category().toLowerCase(Locale.ROOT)));
            }
            if (filter.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), filter.minPrice()));
            }
            if (filter.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), filter.maxPrice()));
            }
            boolean countQuery = query.getResultType() == Long.class || query.getResultType() == long.class;
            if (filter.sort() == ProductSort.RATING && !countQuery) {
                // Highest average first; unrated products (no reviews) last; id keeps paging stable.
                query.orderBy(cb.desc(cb.coalesce(averageRating(root, query, cb), 0.0)), cb.asc(root.get("id")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Gym-only catalogue: name, category or description contains one of {@link GymCatalogPolicy#keywords()}
     * (case-insensitive), the same rule as {@link GymCatalogPolicy#isGymRelevant}.
     */
    public static Specification<ProductEntity> gymRelevant() {
        return (root, query, cb) -> {
            List<Predicate> any = new ArrayList<>();
            for (String keyword : GymCatalogPolicy.keywords()) {
                String pattern = "%" + escapeLike(keyword.toLowerCase(Locale.ROOT)) + "%";
                any.add(cb.like(cb.lower(root.get("name")), pattern, ESCAPE));
                any.add(cb.like(cb.lower(root.get("category")), pattern, ESCAPE));
                any.add(cb.like(cb.lower(root.get("description")), pattern, ESCAPE));
            }
            return cb.or(any.toArray(Predicate[]::new));
        };
    }

    private static Expression<Double> averageRating(Root<ProductEntity> product,
                                                    jakarta.persistence.criteria.CriteriaQuery<?> query,
                                                    CriteriaBuilder cb) {
        Subquery<Double> average = query.subquery(Double.class);
        Root<ProductReviewEntity> review = average.from(ProductReviewEntity.class);
        average.select(cb.avg(review.get("rating")))
                .where(cb.equal(review.get("product").get("id"), product.get("id")));
        return average;
    }

    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
