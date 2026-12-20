package com.searchapi.model;

public record ProductDto(String id, String name, Category category, int priceCents) {
    static ProductDto from(Product p) {
        return new ProductDto(p.getId(), p.getName(), p.getCategory(), p.getPriceCents());
    }
}
