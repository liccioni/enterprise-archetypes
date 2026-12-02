package dev.archetypes.crm;

import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Keeps customer service cases and enforces the rules that involve several objects (§6.4, §6.6).
 *
 * <p>Every change returns the new version of the case, which replaces the stored one.
 *
 * <p>Common failures: an unknown case, topic, communication or role gives {@link java.util.NoSuchElementException};
 * breaking one of the book's cross-object rules gives {@link dev.archetypes.common.RuleViolationException} with
 * section §6.6. Those rules are: a case is raised by a Customer or CustomerAgent and managed by a
 * CustomerServiceRepresentative; an ordinary communication joins the customer side to a representative, and a
 * routing joins two representatives; the date recorded matches who started the communication; a communication
 * follows on only from one in the same thread; closed threads and cases change no further.
 */
public interface CustomerCommunicationManager {

    /**
     * Opens a case with one thread holding {@code first}. The case and thread start when {@code first} happened.
     *
     * @throws IllegalArgumentException if {@code first}'s identifier is already used
     */
    CustomerServiceCase openCase(
            String title,
            String briefDescription,
            PartyRoleIdentifier raisedBy,
            PartyRoleIdentifier caseManager,
            String priority,
            String topicName,
            String topicDescription,
            Communication first);

    /**
     * Adds a thread holding {@code first} to an open case.
     *
     * @throws IllegalArgumentException if the topic is already used in the case, or {@code first}'s identifier is
     */
    CustomerServiceCase startNewThread(
            CustomerServiceCaseIdentifier caseId, String topicName, String briefDescription, Communication first);

    /**
     * Adds a communication to an open thread of an open case.
     *
     * @throws IllegalArgumentException if the communication's identifier is already used
     */
    CustomerServiceCase addCommunication(
            CustomerServiceCaseIdentifier caseId, String topicName, Communication communication);

    /** Adds an action to a communication in an open case (§6.7). */
    CustomerServiceCase addAction(
            CustomerServiceCaseIdentifier caseId, CommunicationIdentifier communicationId, Action action);

    /**
     * Records an actual outcome of one of a communication's actions, in an open case (§6.7).
     *
     * @throws IllegalArgumentException if the communication has no action at {@code actionIndex}
     */
    CustomerServiceCase recordOutcome(
            CustomerServiceCaseIdentifier caseId,
            CommunicationIdentifier communicationId,
            int actionIndex,
            Outcome outcome);

    /** Ends an open thread; {@code terminator} is nullable. */
    CustomerServiceCase endThread(
            CustomerServiceCaseIdentifier caseId, String topicName, Instant end, PartySignature terminator);

    /** Closes an open case, ending its open threads at the same instant. */
    CustomerServiceCase closeCase(CustomerServiceCaseIdentifier caseId, Instant end);

    Optional<CustomerServiceCase> findCase(CustomerServiceCaseIdentifier caseId);

    /** Every case raised by this role, in the order opened. */
    List<CustomerServiceCase> casesRaisedBy(PartyRoleIdentifier role);

    /** The communications that follow on from this one, in the order added. */
    List<Communication> nextCommunications(
            CustomerServiceCaseIdentifier caseId, CommunicationIdentifier communicationId);
}
