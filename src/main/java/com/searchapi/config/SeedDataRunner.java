package com.searchapi.config;

import com.searchapi.model.Category;
import com.searchapi.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class SeedDataRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataRunner.class);
    private static final int GENERATED = 50_000;
    private static final int BATCH = 5_000;

    private final MongoTemplate mongo;

    public SeedDataRunner(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void run(ApplicationArguments args) {
        long existing = mongo.count(new Query(), Product.class);
        if (existing > 0) {
            log.info("Seeding skipped: products collection already has {} documents", existing);
            return;
        }
        log.info("Seeding {} products...", GENERATED + fixtures().size());
        mongo.insert(fixtures(), Product.class);
        Category[] cats = Category.values();
        List<Product> batch = new ArrayList<>(BATCH);
        for (int i = 1; i <= GENERATED; i++) {
            batch.add(product(String.format("ITEM-%05d", i), String.format("Item %05d", i),
                    cats[i % cats.length], 500 + (i % 200) * 25, true));
            if (batch.size() == BATCH) {
                mongo.insert(batch, Product.class);
                batch = new ArrayList<>(BATCH);
            }

        }
        if (!batch.isEmpty()) {
            mongo.insert(batch, Product.class);
        }
        log.info("Seeding finished: {} documents", mongo.count(new Query(), Product.class));
    }

    public static List<Product> fixtures() {
        return List.of(
                product("FIX-001", "Alpha Drill", Category.TOOLS, 10000, true),
                product("FIX-002", "Alpha Drill", Category.TOOLS, 12000, true),
                product("FIX-003", "Alpha Driver", Category.TOOLS, 4500, true),
                product("FIX-004", "Alpha Hidden", Category.TOOLS, 999, false),
                product("FIX-005", "A+B Adapter", Category.ELECTRONICS, 1500, true),
                product("FIX-006", "AB Adapter", Category.ELECTRONICS, 1400, true),
                product("FIX-007", "Alpha Notebook", Category.OFFICE, 650, true));
    }

    private static Product product(String id, String name, Category category, int priceCents, boolean active) {
        return new Product(id, name, name.toLowerCase(Locale.ROOT), category, priceCents, active);
    }


}
