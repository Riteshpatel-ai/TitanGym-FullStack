package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.ProductEntity;
import com.titangym.ecommerce.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Inserts the demo gym catalogue at startup when {@code app.seed-gym-catalog=true}.
 * Idempotent: a product is skipped when one with the same name already exists.
 */
@Component
// Runs after PriceUsdToInrMigration (HIGHEST_PRECEDENCE), so rupee seeds are never multiplied by the D5 conversion.
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty(name = "app.seed-gym-catalog", havingValue = "true")
public class GymCatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(GymCatalogSeeder.class);

    private record Seed(String name, int price, String category, int stock, String imageUrl, String description) {
    }

    private static final List<Seed> CATALOG = List.of(
            new Seed("Adjustable Dumbbell Set, 24 kg", 8999, "equipment", 9, "/assets/gym/dumbbells.jpg",
                    "Two dumbbells that adjust from 2.5 to 24 kg with a turn of the dial."),
            new Seed("Whey Protein, Chocolate, 1 kg", 2499, "supplements", 40, "/assets/gym/whey-protein.jpg",
                    "Chocolate whey protein powder with about 24 g of protein per scoop."),
            new Seed("Training Shoes", 3999, "footwear", 4, "/assets/nike_shoe_white.jpg",
                    "Lightweight shoes with a flat, grippy sole for lifting and gym workouts."),
            new Seed("Cast Iron Kettlebell, 12 kg", 2199, "equipment", 0, "/assets/gym/kettlebell.jpg",
                    "A 12 kg cast iron kettlebell with a wide handle for swings and presses."),
            new Seed("Yoga Mat, 6 mm", 899, "accessories", 25, "/assets/gym/yoga-mat.jpg",
                    "A 6 mm non-slip mat for yoga, stretching and floor exercises."),
            new Seed("Dry-Fit Training T-Shirt", 699, "gym wear", 60, "/assets/gym/training-tshirt.jpg",
                    "A quick-drying polyester T-shirt that wicks sweat during training."),
            new Seed("Resistance Bands, Set of 5", 1199, "accessories", 30, "/assets/gym/resistance-bands.jpg",
                    "Five latex loop bands in increasing resistance levels."),
            new Seed("Creatine Monohydrate, 250 g", 999, "supplements", 3, "/assets/gym/creatine.jpg",
                    "Unflavoured creatine monohydrate powder, 250 g."),
            new Seed("Weightlifting Gloves", 499, "accessories", 50, "/assets/gym/gloves.jpg",
                    "Padded gloves that protect palms and improve grip on bars and dumbbells."),
            new Seed("Shaker Bottle, 700 ml", 349, "accessories", 80, "/assets/gym/shaker.jpg",
                    "A 700 ml leak-proof shaker bottle with a mixing ball."),
            new Seed("Pull-up Bar, Doorway", 1499, "equipment", 15, "/assets/gym/pullup-bar.jpg",
                    "A pull-up bar that fits standard door frames without screws."),
            new Seed("Gym Shorts with Zip Pocket", 799, "gym wear", 35, "/assets/gym/gym-shorts.jpg",
                    "Lightweight training shorts with a zipped pocket for keys or a phone."),
            new Seed("Pre-Workout, Fruit Punch, 300 g", 1799, "supplements", 20, "/assets/gym/pre-workout.jpg",
                    "Fruit punch flavoured pre-workout powder, 300 g."),
            new Seed("Skipping Rope, Speed Cable", 449, "accessories", 45, "/assets/gym/skipping-rope.jpg",
                    "An adjustable steel-cable speed rope for cardio and double-unders.")
    );

    private final ProductRepository productRepository;

    /** Seed name to its rupee price; PriceUsdToInrMigration skips rows that match one exactly. */
    static Map<String, BigDecimal> seededPrices() {
        return CATALOG.stream().collect(Collectors.toUnmodifiableMap(Seed::name, seed -> BigDecimal.valueOf(seed.price())));
    }

    public GymCatalogSeeder(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        int inserted = 0;
        for (Seed seed : CATALOG) {
            if (productRepository.existsByName(seed.name())) {
                continue;
            }
            productRepository.save(new ProductEntity(seed.name(), seed.description(),
                    BigDecimal.valueOf(seed.price()), seed.imageUrl(), seed.category(), seed.stock()));
            inserted++;
        }
        log.info("gym_catalog_seed inserted={} skipped={}", inserted, CATALOG.size() - inserted);
    }
}
