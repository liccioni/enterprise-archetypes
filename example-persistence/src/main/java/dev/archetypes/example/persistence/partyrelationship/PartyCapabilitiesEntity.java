package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/** The persistence shape of a party's {@link dev.archetypes.partyrelationship.Capabilities} (§5.9). */
@Entity
@Table(name = "party_capabilities")
public class PartyCapabilitiesEntity {

    @Id
    @Column(name = "party_id", length = 100)
    String partyId;

    /** The facts' {@link dev.archetypes.rule.RuleContext} as JSON. */
    @Lob
    @Column(nullable = false)
    String facts;

    protected PartyCapabilitiesEntity() {}

    PartyCapabilitiesEntity(String partyId, String facts) {
        this.partyId = partyId;
        this.facts = facts;
    }
}
