package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Something a communication calls for, such as checking whether goods were despatched (§6.7).
 *
 * <p>Actions are part of the communication that generated them; changing one gives a new version.
 *
 * @param description what is to be done
 * @param reason why; nullable
 * @param status where it has got to
 * @param start when it started
 * @param end when it ended; nullable unless the action is {@link ActionStatus#CLOSED}, and not before {@code start}
 * @param initiator who started it; nullable
 * @param approvers who signed it off; may be empty
 * @param possibleOutcomes the outcomes it may have, if known in advance; may be empty
 * @param actualOutcomes what has happened so far, oldest first; at least one
 */
public record Action(
        String description,
        String reason,
        ActionStatus status,
        Instant start,
        Instant end,
        PartySignature initiator,
        List<PartySignature> approvers,
        List<Outcome> possibleOutcomes,
        List<Outcome> actualOutcomes) {

    public Action {
        Preconditions.requireNonBlank(description, "description");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(start, "start");
        approvers = List.copyOf(Objects.requireNonNull(approvers, "approvers"));
        possibleOutcomes = List.copyOf(Objects.requireNonNull(possibleOutcomes, "possibleOutcomes"));
        actualOutcomes = List.copyOf(Objects.requireNonNull(actualOutcomes, "actualOutcomes"));
        if (actualOutcomes.isEmpty()) {
            throw new IllegalArgumentException("§6.7 an action needs at least one actual outcome");
        }
        if (status == ActionStatus.CLOSED && end == null) {
            throw new IllegalArgumentException("a closed action needs an end");
        }
        if (end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be before start");
        }
    }

    /** A new pending action whose only actual outcome so far is {@value Outcome#PENDING}. */
    public static Action pending(String description, Instant start) {
        return new Action(description, null, ActionStatus.PENDING, start, null, null, List.of(), List.of(),
                List.of(new Outcome(Outcome.PENDING, null, List.of())));
    }

    /** This action with {@code outcome} appended to its actual outcomes. */
    public Action withActualOutcome(Outcome outcome) {
        Objects.requireNonNull(outcome, "outcome");
        List<Outcome> outcomes = new ArrayList<>(actualOutcomes);
        outcomes.add(outcome);
        return new Action(description, reason, status, start, end, initiator, approvers, possibleOutcomes, outcomes);
    }

    /**
     * This action closed at {@code end}.
     *
     * @throws IllegalArgumentException if {@code end} is before the start
     */
    public Action close(Instant end) {
        Objects.requireNonNull(end, "end");
        return new Action(description, reason, ActionStatus.CLOSED, start, end, initiator, approvers,
                possibleOutcomes, actualOutcomes);
    }
}
