package dev.archetypes.example.persistence.web;

import dev.archetypes.partyrelationship.AssignedResponsibility;
import java.time.Instant;

/** A responsibility given to a role, as the API shows it (§5.8). Period ends and signature fields are nullable. */
record AssignedResponsibilityView(
        String name,
        String description,
        boolean mandatory,
        Instant validFrom,
        Instant validTo,
        String signedBy,
        Instant signedAt,
        String reason) {

    static AssignedResponsibilityView of(AssignedResponsibility assigned) {
        var signature = assigned.assignedBy();
        return new AssignedResponsibilityView(assigned.name(), assigned.description(), assigned.mandatory(),
                assigned.period().validFrom(), assigned.period().validTo(),
                signature == null ? null : signature.partyIdentifier().identifier(),
                signature == null ? null : signature.when(),
                signature == null ? null : signature.reason());
    }
}
