package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.Address;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * One exchange between the business and a customer, or between two of the business's representatives (§6.5, §6.6).
 *
 * <p>The book makes Communication a PartyRelationship subtype; here it is its own record with its own identifier,
 * since the library's relationships are unique per pair of roles and a customer talks to the same representative
 * many times. The cross-object rules (which roles may take part, whether the previous communication is in the same
 * thread) are checked by the {@link CustomerCommunicationManager}. Equality and hash code use {@link #id()} only.
 *
 * @param id unique identifier
 * @param supplier the role that started the communication (§6.6)
 * @param client the role it was addressed to; not the supplier
 * @param participants other roles that took part; may be empty, never containing the supplier or client
 * @param fromAddress where it came from
 * @param toAddress where it went
 * @param when the date sent or received, depending on who started it (see {@link #dateSent()})
 * @param initiatedByCustomerSide whether a Customer or CustomerAgent started it, so {@code when} is the date received
 * @param content what was said
 * @param outcome how the communication ended, as text; nullable
 * @param previous the communication this one follows on from; nullable, never this one
 * @param routing present when this is a routing between representatives; nullable
 * @param actions what the communication generated (§6.7); may be empty
 */
public record Communication(
        CommunicationIdentifier id,
        PartyRoleIdentifier supplier,
        PartyRoleIdentifier client,
        Set<PartyRoleIdentifier> participants,
        Address fromAddress,
        Address toAddress,
        Instant when,
        boolean initiatedByCustomerSide,
        String content,
        String outcome,
        CommunicationIdentifier previous,
        Routing routing,
        List<Action> actions) {

    public Communication {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(supplier, "supplier");
        Objects.requireNonNull(client, "client");
        participants = Set.copyOf(Objects.requireNonNull(participants, "participants"));
        Objects.requireNonNull(fromAddress, "fromAddress");
        Objects.requireNonNull(toAddress, "toAddress");
        Objects.requireNonNull(when, "when");
        Preconditions.requireNonBlank(content, "content");
        Preconditions.requireNullOrNonBlank(outcome, "outcome");
        actions = List.copyOf(Objects.requireNonNull(actions, "actions"));
        if (supplier.equals(client)) {
            throw new IllegalArgumentException("supplier and client must be different roles");
        }
        if (participants.contains(supplier) || participants.contains(client)) {
            throw new IllegalArgumentException("participants must not include the supplier or client");
        }
        if (id.equals(previous)) {
            throw new IllegalArgumentException("a communication can't follow on from itself");
        }
    }

    /** When a representative sent it; empty if the customer side started it (§6.6). */
    public Optional<Instant> dateSent() {
        return initiatedByCustomerSide ? Optional.empty() : Optional.of(when);
    }

    /** When the business received it; empty if a representative started it (§6.6). */
    public Optional<Instant> dateReceived() {
        return initiatedByCustomerSide ? Optional.of(when) : Optional.empty();
    }

    /** This communication with {@code action} appended. */
    public Communication withAction(Action action) {
        Objects.requireNonNull(action, "action");
        List<Action> changed = new ArrayList<>(actions);
        changed.add(action);
        return withActions(changed);
    }

    /**
     * This communication with {@code outcome} appended to the actual outcomes of the action at {@code actionIndex}.
     *
     * @throws IllegalArgumentException if there is no action at that index
     */
    public Communication withActualOutcome(int actionIndex, Outcome outcome) {
        Objects.requireNonNull(outcome, "outcome");
        if (actionIndex < 0 || actionIndex >= actions.size()) {
            throw new IllegalArgumentException("no action at index " + actionIndex);
        }
        List<Action> changed = new ArrayList<>(actions);
        changed.set(actionIndex, actions.get(actionIndex).withActualOutcome(outcome));
        return withActions(changed);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Communication that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    private Communication withActions(List<Action> changed) {
        return new Communication(id, supplier, client, participants, fromAddress, toAddress, when,
                initiatedByCustomerSide, content, outcome, previous, routing, changed);
    }
}
