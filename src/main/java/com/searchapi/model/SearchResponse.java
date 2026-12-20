package com.searchapi.model;

import java.util.List;

public record SearchResponse(
        List<ProductDto> items,
        int page,
        int size,
        long total,
        int totalPages
) {
}
