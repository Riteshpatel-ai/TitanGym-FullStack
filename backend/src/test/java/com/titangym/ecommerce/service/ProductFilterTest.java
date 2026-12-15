package com.titangym.ecommerce.service;

import com.titangym.ecommerce.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductFilterTest {

    @ParameterizedTest
    @CsvSource({"relevance, RELEVANCE", "price_asc, PRICE_ASC", "price_desc, PRICE_DESC", "newest, NEWEST",
            "rating, RATING"})
    void acceptsDocumentedSorts(String param, ProductSort expected) {
        assertThat(ProductSort.fromParam(param)).isEqualTo(expected);
    }

    @Test
    void blankSortIsRelevanceAndBlankTextIsNoFilter() {
        ProductFilter filter = ProductFilter.of("  ", "", null, null, null);

        assertThat(filter.sort()).isEqualTo(ProductSort.RELEVANCE);
        assertThat(filter.search()).isNull();
        assertThat(filter.category()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"price", "PRICE_ASC", "name", "id desc"})
    void unknownSortIs400(String sort) {
        assertThatThrownBy(() -> ProductFilter.of(null, null, null, null, sort))
                .isInstanceOf(BadRequestException.class).hasMessageStartingWith("sort must be one of");
    }

    @Test
    void negativeOrInvertedPriceRangeIs400() {
        assertThatThrownBy(() -> ProductFilter.of(null, null, new BigDecimal("-1"), null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ProductFilter.of(null, null, null, new BigDecimal("-1"), null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ProductFilter.of(null, null, new BigDecimal("3000"), new BigDecimal("999"), null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void overlongSearchIs400() {
        assertThatThrownBy(() -> ProductFilter.of("x".repeat(101), null, null, null, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void likeWildcardsAreEscaped() {
        assertThat(ProductSpecifications.escapeLike("50%_off\\")).isEqualTo("50\\%\\_off\\\\");
    }

    @Test
    void ratingRoundsToOneDecimal() {
        assertThat(ProductEnricher.roundRating(4.6666)).isEqualTo(4.7);
        assertThat(ProductEnricher.roundRating(4.25)).isEqualTo(4.3);
        assertThat(ProductEnricher.roundRating(null)).isNull();
    }
}
