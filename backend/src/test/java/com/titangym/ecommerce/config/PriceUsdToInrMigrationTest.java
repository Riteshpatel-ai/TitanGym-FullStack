package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.DataMigrationRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D5 (docs/features/shop-features/spec.md): stored USD product prices become rupees (x83) exactly once,
 * recorded in data_migrations. Runs against H2 with real commits (no test-managed transaction), like a real start.
 */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(PriceUsdToInrMigration.class)
class PriceUsdToInrMigrationTest {

    @Autowired
    private PriceUsdToInrMigration migration;
    @Autowired
    private ProductRepository products;
    @Autowired
    private DataMigrationRepository dataMigrations;

    @BeforeEach
    void cleanTables() {
        products.deleteAll();
        dataMigrations.deleteAll();
    }

    @Test
    void convertsEveryPriceOnceAndRecordsTheMarker() {
        Long band = products.save(product("Test Band", "10.00")).getId();
        Long bar = products.save(product("Test Bar", "25.50")).getId();

        migration.run(new DefaultApplicationArguments());

        assertThat(price(band)).isEqualByComparingTo("830.00");
        assertThat(price(bar)).isEqualByComparingTo("2116.50");
        assertThat(dataMigrations.existsById(PriceUsdToInrMigration.MIGRATION_ID)).isTrue();
    }

    @Test
    void aSecondRunDoesNothing() {
        Long band = products.save(product("Test Band", "10.00")).getId();

        migration.run(new DefaultApplicationArguments());
        migration.run(new DefaultApplicationArguments());

        assertThat(price(band)).isEqualByComparingTo("830.00");
        assertThat(dataMigrations.count()).isEqualTo(1);
    }

    @Test
    void emptyCatalogStillRecordsTheMarkerSoLaterRowsAreNeverConverted() {
        migration.run(new DefaultApplicationArguments());
        Long later = products.save(product("Test Later", "1499.00")).getId();
        migration.run(new DefaultApplicationArguments());

        assertThat(dataMigrations.existsById(PriceUsdToInrMigration.MIGRATION_ID)).isTrue();
        assertThat(price(later)).isEqualByComparingTo("1499.00");
    }

    @Test
    void rowsAlreadySeededInRupeesAreNotMultiplied() {
        // A database where this branch's seeder already ran before the merge: name and price match the seed exactly.
        Long seeded = products.save(product("Yoga Mat, 6 mm", "899")).getId();
        Long legacy = products.save(product("Test Legacy Gloves", "6.00")).getId();

        migration.run(new DefaultApplicationArguments());

        assertThat(price(seeded)).isEqualByComparingTo("899");
        assertThat(price(legacy)).isEqualByComparingTo("498.00");
    }

    @Test
    void seederRunsAfterTheConversionSoFreshSeedsStayInRupees() {
        List<Object> runners = new ArrayList<>(List.of(
                new GymCatalogSeeder(products), migration));
        AnnotationAwareOrderComparator.sort(runners);
        assertThat(runners.get(0)).isSameAs(migration);

        Long legacy = products.save(product("Test Legacy Rope", "2.00")).getId();
        migration.run(new DefaultApplicationArguments());
        new GymCatalogSeeder(products).run(new DefaultApplicationArguments());
        migration.run(new DefaultApplicationArguments());

        assertThat(price(legacy)).isEqualByComparingTo("166.00");
        assertThat(products.findAll()).filteredOn(p -> p.getName().equals("Whey Protein, Chocolate, 1 kg"))
                .singleElement().satisfies(p -> assertThat(p.getPrice()).isEqualByComparingTo("2499"));
    }

    private BigDecimal price(Long id) {
        return products.findById(id).orElseThrow().getPrice();
    }

    private static ProductEntity product(String name, String price) {
        return new ProductEntity(name, "Test product", new BigDecimal(price), "/t.jpg", "equipment", 5);
    }

    @Test
    /** Two instances start at once: the loser's marker insert hits the primary key, so it converts nothing. */
    void anotherInstanceWinningTheMarkerMeansThisOneChangesNothing() {
        ProductRepository productRepo = mock(ProductRepository.class);
        DataMigrationRepository markerRepo = mock(DataMigrationRepository.class);
        when(markerRepo.existsById(anyString())).thenReturn(false);
        when(markerRepo.insertMarker(anyString(), any(Instant.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);

        new PriceUsdToInrMigration(productRepo, markerRepo, txManager).run(new DefaultApplicationArguments());

        verify(productRepo, never()).findAll();
        verify(productRepo, never()).saveAll(any());
    }

    @Test
    void disabledFlagRegistersNothingAndEnabledOrMissingRegistersTheRunner() {
        ApplicationContextRunner contextRunner = new ApplicationContextRunner()
                .withBean(ProductRepository.class, () -> mock(ProductRepository.class))
                .withBean(DataMigrationRepository.class, () -> mock(DataMigrationRepository.class))
                .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
                .withUserConfiguration(PriceUsdToInrMigration.class);

        contextRunner.withPropertyValues("app.migrate.prices-usd-to-inr=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(PriceUsdToInrMigration.class));
        contextRunner.withPropertyValues("app.migrate.prices-usd-to-inr=true")
                .run(ctx -> assertThat(ctx).hasSingleBean(PriceUsdToInrMigration.class));
        contextRunner.run(ctx -> assertThat(ctx).hasSingleBean(PriceUsdToInrMigration.class));
    }
}
