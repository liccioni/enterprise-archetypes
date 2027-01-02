package dev.archetypes.example.spring.product;

import dev.archetypes.example.persistence.support.StringListConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import java.util.List;

/** The persistence shape of a {@link dev.archetypes.product.ProductFeatureType}; its values a sorted JSON array. */
@Embeddable
public class FeatureEmbeddable {

    @Column(nullable = false, length = 200)
    String name;

    @Column(length = 2000)
    String description;

    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, length = 4000)
    List<String> possibleValues;

    protected FeatureEmbeddable() {}

    FeatureEmbeddable(String name, String description, List<String> possibleValues) {
        this.name = name;
        this.description = description;
        this.possibleValues = possibleValues;
    }
}
