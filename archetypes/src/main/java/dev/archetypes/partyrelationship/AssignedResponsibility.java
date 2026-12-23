package dev.archetypes.partyrelationship;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartySignature;
import java.util.Objects;

/**
 * A responsibility given to one role (§5.8).
 *
 * <p>Its name and description come from the responsibility.
 *
 * @param responsibility what was given
 * @param role the role it was given to
 * @param mandatory whether it came with the role, as one of its type's mandatory responsibilities
 * @param period when it applies; {@link ValidityPeriod#ALWAYS} for no limit
 * @param assignedBy who assigned it; nullable
 */
public record AssignedResponsibility(
        Responsibility responsibility,
        PartyRoleIdentifier role,
        boolean mandatory,
        ValidityPeriod period,
        PartySignature assignedBy) {

    public AssignedResponsibility {
        Objects.requireNonNull(responsibility, "responsibility");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(period, "period");
    }

    public String name() {
        return responsibility.name();
    }

    /** Nullable, as the responsibility's is. */
    public String description() {
        return responsibility.description();
    }
}
