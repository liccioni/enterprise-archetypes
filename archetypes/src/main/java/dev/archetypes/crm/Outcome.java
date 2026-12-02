package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartySignature;
import java.util.List;
import java.util.Objects;

/**
 * A result of an action, possible or actual (§6.7).
 *
 * @param description what the outcome is, e.g. {@code "Goods despatched"}
 * @param reason why it came about; nullable
 * @param approvers who signed it off; may be empty
 */
public record Outcome(String description, String reason, List<PartySignature> approvers) {

    /** The outcome a new action starts with. */
    public static final String PENDING = "Pending";

    public Outcome {
        Preconditions.requireNonBlank(description, "description");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        approvers = List.copyOf(Objects.requireNonNull(approvers, "approvers"));
    }
}
