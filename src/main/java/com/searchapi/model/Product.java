package com.searchapi.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;


@Document(collection = "products")
@CompoundIndexes({
        @CompoundIndex(name = "idx_active_name_id",
                def = "{'active': 1, 'nameKey': 1, '_id': 1}"),
        @CompoundIndex(name = "idx_active_cat_name_id",
                def = "{'active': 1, 'category': 1, 'nameKey': 1, '_id': 1}")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    @Id
    private String id;
    private String name;
    private String nameKey;
    private Category category;
    private int priceCents;
    private boolean active;
}
