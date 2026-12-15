package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import com.titangym.ecommerce.service.GymCatalogPolicy;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GymCatalogSeederTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(ProductRepository.class, () -> mock(ProductRepository.class))
            .withUserConfiguration(GymCatalogSeeder.class);

    @Test
    void notRegisteredByDefault() {
        contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(GymCatalogSeeder.class));
    }

    @Test
    void registeredWhenEnabled() {
        contextRunner.withPropertyValues("app.seed-gym-catalog=true")
                .run(ctx -> assertThat(ctx).hasSingleBean(GymCatalogSeeder.class));
    }

    @Test
    void insertsAllProductsWhenNoneExist() {
        ProductRepository repo = mock(ProductRepository.class);
        when(repo.existsByName(anyString())).thenReturn(false);

        new GymCatalogSeeder(repo).run(new DefaultApplicationArguments());

        ArgumentCaptor<ProductEntity> captor = ArgumentCaptor.forClass(ProductEntity.class);
        verify(repo, times(14)).save(captor.capture());
        ProductEntity first = captor.getAllValues().get(0);
        assertThat(first.getName()).isEqualTo("Adjustable Dumbbell Set, 24 kg");
        assertThat(first.getPrice()).isEqualByComparingTo(new BigDecimal("8999"));
        assertThat(first.getCategory()).isEqualTo("equipment");
        assertThat(first.getQuantity()).isEqualTo(9);
        assertThat(first.getImageUrl()).isEqualTo("/assets/gym/dumbbells.jpg");
        assertThat(captor.getAllValues()).allSatisfy(p -> {
            assertThat(p.getDescription()).isNotBlank().hasSizeLessThanOrEqualTo(1000);
            assertThat(p.getCategory()).isEqualTo(p.getCategory().toLowerCase());
            assertThat(p.getQuantity()).isGreaterThanOrEqualTo(0);
        });
    }

    @Test
    void doesNotDuplicateExistingProducts() {
        ProductRepository repo = mock(ProductRepository.class);
        when(repo.existsByName(anyString())).thenReturn(true);

        new GymCatalogSeeder(repo).run(new DefaultApplicationArguments());

        verify(repo, never()).save(any());
    }

    /** The gym-only listing (app.catalog.gym-only) must never hide our own seeded catalogue. */
    @Test
    void everySeededProductPassesTheGymOnlyRule() {
        ProductRepository repo = mock(ProductRepository.class);
        when(repo.existsByName(anyString())).thenReturn(false);

        new GymCatalogSeeder(repo).run(new DefaultApplicationArguments());

        ArgumentCaptor<ProductEntity> captor = ArgumentCaptor.forClass(ProductEntity.class);
        verify(repo, times(14)).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(p ->
                assertThat(GymCatalogPolicy.isGymRelevant(p)).as(p.getName()).isTrue());
    }
}
