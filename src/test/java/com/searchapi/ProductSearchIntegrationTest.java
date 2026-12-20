package com.searchapi;

import com.searchapi.model.ProductDto;
import com.searchapi.config.SeedDataRunner;
import com.searchapi.model.Product;
import com.searchapi.model.SearchResponse;
import com.searchapi.service.ProductSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "app.seed.enabled=false",
        "spring.data.mongodb.uri=mongodb://localhost:27017/catalog_test"
})
class ProductSearchIntegrationTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ProductSearchService searchService;

    @BeforeEach
    void resetFixtures() {
        mongoTemplate.remove(new Query(), Product.class);
        mongoTemplate.insert(SeedDataRunner.fixtures(), Product.class);
    }

    @Test
    void prefixSearch_isCaseInsensitiveExcludesInactiveAndSortsDeterministically() {
        SearchResponse page0 = searchService.search("  ALPHA  ", "TOOLS", "PREFIX", 0, 2);
        assertEquals(3L, page0.total());
        assertEquals(2, page0.totalPages());
        assertEquals(List.of("FIX-001", "FIX-002"), page0.items().stream().map(ProductDto::id).toList());

        SearchResponse page1 = searchService.search("alpha", "TOOLS", "PREFIX", 1, 2);
        assertEquals(List.of("FIX-003"), page1.items().stream().map(ProductDto::id).toList());

        // Out-of-range page returns empty items with original total
        SearchResponse page2 = searchService.search("alpha", "TOOLS", "PREFIX", 2, 2);
        assertTrue(page2.items().isEmpty());
        assertEquals(3L, page2.total());
    }

    @Test
    void prefixSearch_treatsSpecialAndRegexCharsLiterally() {
        SearchResponse plus = searchService.search("A+B", "", "PREFIX", 0, 20);
        assertEquals(List.of("FIX-005"), plus.items().stream().map(ProductDto::id).toList());

        SearchResponse regex = searchService.search(".*", "", "PREFIX", 0, 20);
        assertEquals(0L, regex.total());
        assertEquals(0, regex.totalPages());
    }

    @Test
    void containsSearch_matchesSubstringsAndKeepsLiteralPlus() {
        SearchResponse prefixMiss = searchService.search("drill", "", "PREFIX", 0, 20);
        assertEquals(0L, prefixMiss.total());

        SearchResponse containsHit = searchService.search("drill", "", "CONTAINS", 0, 20);
        assertEquals(List.of("FIX-001", "FIX-002"), containsHit.items().stream().map(ProductDto::id).toList());

        SearchResponse plus = searchService.search("A+B", "", "CONTAINS", 0, 20);
        assertEquals(List.of("FIX-005"), plus.items().stream().map(ProductDto::id).toList());
    }
}
