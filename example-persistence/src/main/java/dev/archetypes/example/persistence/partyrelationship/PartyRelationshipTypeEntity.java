package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/**
 * The persistence shape of a {@link dev.archetypes.partyrelationship.PartyRelationshipType}, keyed by its name
 * (Phase 7v plan, Decision 2). Never leaves {@link JpaPartyRelationshipManager}.
 */
@Entity
@Table(name = "party_relationship_type")
public class PartyRelationshipTypeEntity {

    @Id
    @Column(length = 200)
    String name;

    @Column(length = 2000)
    String description;

    /** The allowed (client, supplier) role type pairs, sorted so the same type always writes the same rows. */
    @ElementCollection
    @CollectionTable(name = "party_relationship_type_constraint",
            joinColumns = @JoinColumn(name = "relationship_type_name"))
    @OrderColumn(name = "list_index")
    List<RelationshipConstraintEmbeddable> constraints = new ArrayList<>();

    /** The requirements' {@link dev.archetypes.rule.RuleSet} as JSON, or {@code null} for none. */
    @Lob
    String requirements;

    protected PartyRelationshipTypeEntity() {}

    PartyRelationshipTypeEntity(String name, String description, String requirements) {
        this.name = name;
        this.description = description;
        this.requirements = requirements;
    }
}
