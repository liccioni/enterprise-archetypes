package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Lob;

/** The persistence shape of a {@link dev.archetypes.partyrelationship.Responsibility} within its role type. */
@Embeddable
public class ResponsibilityEmbeddable {

    @Column(nullable = false, length = 200)
    String name;

    @Column(length = 2000)
    String description;

    /** Whether the role type makes it mandatory (§5.8). */
    @Column(nullable = false)
    boolean mandatory;

    /** The conditions of satisfaction's {@link dev.archetypes.rule.RuleSet} as JSON, or {@code null} for none. */
    @Lob
    String conditions;

    /** The requirements' {@link dev.archetypes.rule.RuleSet} as JSON, or {@code null} for none. */
    @Lob
    String requirements;

    protected ResponsibilityEmbeddable() {}

    ResponsibilityEmbeddable(String name, String description, boolean mandatory, String conditions,
            String requirements) {
        this.name = name;
        this.description = description;
        this.mandatory = mandatory;
        this.conditions = conditions;
        this.requirements = requirements;
    }
}
