package dev.archetypes.example.persistence.partyrelationship;

import dev.archetypes.party.PartyKind;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The persistence shape of a {@link dev.archetypes.partyrelationship.PartyRoleType}, keyed by its name: the first
 * definition used under a name is the one that counts (Phase 7v plan, Decision 2). Never leaves {@link JpaPartyRelationshipManager}.
 */
@Entity
@Table(name = "party_role_type")
public class PartyRoleTypeEntity {

    @Id
    @Column(length = 200)
    String name;

    @Column(length = 2000)
    String description;

    /** The kinds of party allowed to play the role. */
    @ElementCollection
    @CollectionTable(name = "party_role_type_constraint", joinColumns = @JoinColumn(name = "role_type_name"))
    @Enumerated(EnumType.STRING)
    @Column(name = "type_of_party", length = 20)
    Set<PartyKind> constraints = new HashSet<>();

    /** The requirements' {@link dev.archetypes.rule.RuleSet} as JSON, or {@code null} for none. */
    @Lob
    String requirements;

    /** Its mandatory and optional responsibilities (§5.8). */
    @ElementCollection
    @CollectionTable(name = "party_role_type_responsibility", joinColumns = @JoinColumn(name = "role_type_name"))
    List<ResponsibilityEmbeddable> responsibilities = new ArrayList<>();

    protected PartyRoleTypeEntity() {}

    PartyRoleTypeEntity(String name, String description, String requirements) {
        this.name = name;
        this.description = description;
        this.requirements = requirements;
    }
}
