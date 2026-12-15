package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.DataMigrationRepository;
import com.titangym.ecommerce.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * D5 (docs/features/shop-features/spec.md, owner 15-Dec-2026): product prices from origin/main were stored in USD and
 * shown x83. Prices are now rupees everywhere, so every existing price is multiplied by 83 exactly once.
 *
 * <p>Never twice: in one transaction the marker row {@value #MIGRATION_ID} is inserted FIRST, then prices change.
 * If another instance is doing the same, its uncommitted marker blocks this insert on the primary key; once it
 * commits, this insert fails and this instance changes nothing (once it rolls back, this one applies instead).
 * An empty catalogue still records the marker. Rows whose name and price match {@link GymCatalogSeeder}'s rupee seed
 * exactly are skipped, and this runner is ordered before the seeder, so seeded rupee prices are never multiplied.
 *
 * <p>Switch: {@code app.migrate.prices-usd-to-inr} (env MIGRATE_PRICES_USD_TO_INR, default true). Logs counts only.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "app.migrate.prices-usd-to-inr", havingValue = "true", matchIfMissing = true)
public class PriceUsdToInrMigration implements ApplicationRunner {

    public static final String MIGRATION_ID = "2026-12-15-prices-usd-to-inr";
    static final BigDecimal USD_TO_INR = BigDecimal.valueOf(83);

    private static final Logger log = LoggerFactory.getLogger(PriceUsdToInrMigration.class);

    private final ProductRepository productRepository;
    private final DataMigrationRepository dataMigrationRepository;
    private final TransactionTemplate transactionTemplate;

    public PriceUsdToInrMigration(ProductRepository productRepository, DataMigrationRepository dataMigrationRepository,
                                  PlatformTransactionManager transactionManager) {
        this.productRepository = productRepository;
        this.dataMigrationRepository = dataMigrationRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (dataMigrationRepository.existsById(MIGRATION_ID)) {
            log.info("data_migration id={} status=already_applied", MIGRATION_ID);
            return;
        }
        try {
            transactionTemplate.executeWithoutResult(status -> apply());
        } catch (DataIntegrityViolationException alreadyClaimed) {
            log.info("data_migration id={} status=applied_by_another_instance", MIGRATION_ID);
        }
    }

    private void apply() {
        dataMigrationRepository.insertMarker(MIGRATION_ID, Instant.now());

        Map<String, BigDecimal> seeded = GymCatalogSeeder.seededPrices();
        List<ProductEntity> all = productRepository.findAll();
        int converted = 0;
        int skippedSeeded = 0;
        for (ProductEntity product : all) {
            BigDecimal price = product.getPrice();
            if (price == null) {
                continue;
            }
            BigDecimal seedPrice = seeded.get(product.getName());
            if (seedPrice != null && seedPrice.compareTo(price) == 0) {
                skippedSeeded++;
                continue;
            }
            product.setPrice(price.multiply(USD_TO_INR));
            converted++;
        }
        productRepository.saveAll(all);
        log.info("data_migration id={} status=applied products={} converted={} skipped_seeded={}",
                MIGRATION_ID, all.size(), converted, skippedSeeded);
    }
}
