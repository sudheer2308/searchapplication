package com.searchapi.service;

import com.searchapi.model.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ProductSearchService {

    private static final int MAX_QUERY_LENGTH = 80;
    private static final int MAX_PAGE = 1000;
    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 100;

    private final MongoTemplate mongoTemplate;

    public ProductSearchService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public SearchResponse search(String rawQuery, String rawCategory, String match, int page, int size) {
        String prefix = normalizeQuery(rawQuery);
        Category category = parseCategory(rawCategory);
        SearchMode searchMode = parseSearchMode(match); // throws if invalid
        validatePagination(page, size);

        Criteria criteria = Criteria.where("active").is(true);
        if (category != null) {
            criteria = criteria.and("category").is(category);
        }
        if (!prefix.isEmpty()) {
            if (searchMode == SearchMode.PREFIX) {
                // Fast B-tree index range scan (IXSCAN)
                criteria = criteria.and("nameKey").gte(prefix).lt(prefix + "\uffff");
            } else {
                // Unanchored literal substring match — Pattern.quote prevents regex injection
                criteria = criteria.and("nameKey").regex(Pattern.quote(prefix));
            }
        }

        // Total matching active count before pagination
        long total = mongoTemplate.count(new Query(criteria), Product.class);

        Query pageQuery = new Query(criteria)
                .with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
                .skip((long) page * size)
                .limit(size);

        List<ProductDto> items = mongoTemplate.find(pageQuery, Product.class).stream()
                .map(p -> new ProductDto(p.getId(), p.getName(), p.getCategory(), p.getPriceCents()))
                .toList();

        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new SearchResponse(items, page, size, total, totalPages);
    }

    public SearchMode parseSearchMode(String match) {
        if (match == null || match.trim().isEmpty()) return SearchMode.PREFIX;
        try {
            return SearchMode.valueOf(match.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("match must be PREFIX or CONTAINS");
        }
    }

    String normalizeQuery(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new IllegalArgumentException("q must not exceed " + MAX_QUERY_LENGTH + " characters");
        }
        return trimmed;
    }

    Category parseCategory(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return Category.valueOf(raw.trim()); // Case-sensitive enum check per spec
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("category must be TOOLS, OFFICE, or ELECTRONICS");
        }
    }

    void validatePagination(int page, int size) {
        if (page < 0 || page > MAX_PAGE) {
            throw new IllegalArgumentException("page must be between 0 and " + MAX_PAGE);
        }
        if (size < MIN_SIZE || size > MAX_SIZE) {
            throw new IllegalArgumentException("size must be between " + MIN_SIZE + " and " + MAX_SIZE);
        }
    }
}
