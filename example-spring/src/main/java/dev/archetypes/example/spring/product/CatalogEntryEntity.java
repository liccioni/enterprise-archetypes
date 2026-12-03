package dev.archetypes.example.spring.product;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The persistence shape of a {@link dev.archetypes.product.CatalogEntry}, keyed by its catalog identifier. */
@Entity
@Table(name = "catalog_entry")
public class CatalogEntryEntity {

    @Id
    @Column(length = 200)
    String catalogIdentifier;

    /** The order entries were added in. */
    @Column(nullable = false)
    long seq;

    @Column(length = 2000)
    String description;

    @ElementCollection
    @CollectionTable(name = "catalog_entry_category", joinColumns = @JoinColumn(name = "catalog_identifier"))
    @Column(name = "category", length = 200)
    Set<String> categories = new HashSet<>();

    /** The product identifiers the entry stands for, in order. */
    @ElementCollection
    @CollectionTable(name = "catalog_entry_product", joinColumns = @JoinColumn(name = "catalog_identifier"))
    @OrderColumn(name = "list_index")
    @Column(name = "product_type_id", length = 100)
    List<String> products = new ArrayList<>();

    protected CatalogEntryEntity() {}

    CatalogEntryEntity(String catalogIdentifier, String description) {
        this.catalogIdentifier = catalogIdentifier;
        this.description = description;
    }
}
