package dev.archetypes.example.persistence.party;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** The persistence shape of an {@link dev.archetypes.party.OrganizationName}. */
@Embeddable
public class OrganizationNameEmbeddable {

    @Column(nullable = false, length = 500)
    String name;

    @Column(name = "name_use", length = 200)
    String use;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validFrom;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validTo;

    protected OrganizationNameEmbeddable() {}

    OrganizationNameEmbeddable(String name, String use, Instant validFrom, Instant validTo) {
        this.name = name;
        this.use = use;
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
