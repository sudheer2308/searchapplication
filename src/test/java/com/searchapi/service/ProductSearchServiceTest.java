package com.searchapi.service;

import com.searchapi.model.Category;
import com.searchapi.model.Product;
import com.searchapi.model.SearchMode;
import com.searchapi.model.SearchResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductSearchServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private ProductSearchService searchService;

    @Test
    void normalizeQuery_trimsAndLowercases() {
        assertEquals("alpha", searchService.normalizeQuery("  ALPHA  "));
        assertEquals("", searchService.normalizeQuery(null));
        assertEquals("", searchService.normalizeQuery("   "));
    }

    @Test
    void normalizeQuery_rejectsOver80Chars() {
        String tooLong = "a".repeat(81);
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> searchService.normalizeQuery(tooLong)
        );
        assertTrue(ex.getMessage().contains("80"));
    }

    @Test
    void parseCategory_acceptsValidOrBlankAndRejectsInvalid() {
        assertNull(searchService.parseCategory(null));
        assertNull(searchService.parseCategory(""));
        assertEquals(Category.TOOLS, searchService.parseCategory("TOOLS"));
        assertThrows(IllegalArgumentException.class, () -> searchService.parseCategory("TO"));
        assertThrows(IllegalArgumentException.class, () -> searchService.parseCategory("tools"));
    }

    @Test
    void parseSearchMode_defaultsToPrefixAndRejectsInvalid() {
        assertEquals(SearchMode.PREFIX, searchService.parseSearchMode(null));
        assertEquals(SearchMode.PREFIX, searchService.parseSearchMode(""));
        assertEquals(SearchMode.PREFIX, searchService.parseSearchMode("prefix"));
        assertEquals(SearchMode.CONTAINS, searchService.parseSearchMode("CONTAINS"));
        assertThrows(IllegalArgumentException.class, () -> searchService.parseSearchMode("REGEX"));
    }

    @Test
    void validatePagination_rejectsOutOfRangeValues() {
        assertDoesNotThrow(() -> searchService.validatePagination(0, 20));
        assertThrows(IllegalArgumentException.class, () -> searchService.validatePagination(-1, 20));
        assertThrows(IllegalArgumentException.class, () -> searchService.validatePagination(1001, 20));
        assertThrows(IllegalArgumentException.class, () -> searchService.validatePagination(0, 0));
        assertThrows(IllegalArgumentException.class, () -> searchService.validatePagination(0, 101));
    }

    @Test
    void search_mapsProductsToDtoAndComputesTotalPages() {
        Product p1 = new Product("FIX-001", "Alpha Drill", "alpha drill", Category.TOOLS, 10000, true);
        Product p2 = new Product("FIX-002", "Alpha Drill", "alpha drill", Category.TOOLS, 12000, true);

        when(mongoTemplate.count(any(Query.class), eq(Product.class))).thenReturn(3L);
        when(mongoTemplate.find(any(Query.class), eq(Product.class))).thenReturn(List.of(p1, p2));

        SearchResponse response = searchService.search("  ALPHA ", "TOOLS", "PREFIX", 0, 2);

        assertEquals(3L, response.total());
        assertEquals(2, response.totalPages());
        assertEquals(0, response.page());
        assertEquals(2, response.size());
        assertEquals(2, response.items().size());
        assertEquals("FIX-001", response.items().get(0).id());
        assertEquals("FIX-002", response.items().get(1).id());

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(Product.class));
        assertEquals(2, queryCaptor.getValue().getLimit());
        assertEquals(0L, queryCaptor.getValue().getSkip());
    }
}
