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
import java.util.List;

/**
 * The persistence shape of a {@link dev.archetypes.product.ProductType}, keyed by its product identifier
 * (Decision 4), with its features and prices in element collections. Never leaves {@link JpaProductCatalog}.
 */
@Entity
@Table(name = "product_type")
public class ProductTypeEntity {

    @Id
    @Column(length = 100)
    String id;

    /** The order types were first added in, so finders list them as the in-memory catalog does. */
    @Column(nullable = false)
    long seq;

    @Column(nullable = false, length = 500)
    String name;

    @Column(length = 2000)
    String description;

    @ElementCollection
    @CollectionTable(name = "product_type_mandatory_feature", joinColumns = @JoinColumn(name = "product_type_id"))
    @OrderColumn(name = "list_index")
    List<FeatureEmbeddable> mandatoryFeatures = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_type_optional_feature", joinColumns = @JoinColumn(name = "product_type_id"))
    @OrderColumn(name = "list_index")
    List<FeatureEmbeddable> optionalFeatures = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_type_price", joinColumns = @JoinColumn(name = "product_type_id"))
    @OrderColumn(name = "list_index")
    List<PriceEmbeddable> prices = new ArrayList<>();

    protected ProductTypeEntity() {}

    ProductTypeEntity(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }
}
