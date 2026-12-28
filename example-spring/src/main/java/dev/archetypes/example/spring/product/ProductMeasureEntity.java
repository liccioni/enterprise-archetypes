package dev.archetypes.example.spring.product;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

/** The units a product type is sold by (§7.24), by reference: its preferred unit and the others it may be sold in. */
@Entity
@Table(name = "product_type_measure")
class ProductMeasureEntity {

    @Id
    @Column(name = "product_type_id", length = 100)
    String productTypeId;

    @Column(name = "preferred_unit", length = 128)
    String preferredUnit;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_type_measure_unit", joinColumns = @JoinColumn(name = "product_type_id"))
    @Column(name = "unit", length = 128)
    Set<String> units = new LinkedHashSet<>();

    protected ProductMeasureEntity() {}

    ProductMeasureEntity(String productTypeId, String preferredUnit, Set<String> units) {
        this.productTypeId = productTypeId;
        this.preferredUnit = preferredUnit;
        this.units = new LinkedHashSet<>(units);
    }
}
