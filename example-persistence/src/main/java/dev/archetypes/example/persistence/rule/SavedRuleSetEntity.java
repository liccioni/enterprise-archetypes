package dev.archetypes.example.persistence.rule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/** A rule set saved from the rule playground, its {@link dev.archetypes.rule.RuleSet} as {@link RuleSetJson}. */
@Entity
@Table(name = "saved_rule_set")
public class SavedRuleSetEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(nullable = false, length = 200)
    String name;

    @Lob
    @Column(name = "rule_set", nullable = false)
    String ruleSet;

    @Column(name = "saved_at", nullable = false)
    Instant savedAt;

    protected SavedRuleSetEntity() {}

    SavedRuleSetEntity(String id, String name, String ruleSet, Instant savedAt) {
        this.id = id;
        this.name = name;
        this.ruleSet = ruleSet;
        this.savedAt = savedAt;
    }
}
