package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A customer's issue and every thread of communication about it (§6.6, Table 6.2).
 *
 * <p>The book records open/closed as a status; here a case is open while it has no {@code end}. Which roles may
 * raise and manage a case is checked by the {@link CustomerCommunicationManager}. Equality and hash code use
 * {@link #id()} only.
 *
 * @param id unique identifier
 * @param title short name of the issue
 * @param briefDescription nullable
 * @param raisedBy the Customer or CustomerAgent role that raised it
 * @param caseManager the CustomerServiceRepresentative role responsible for it
 * @param priority the business's own scale, e.g. {@code "high"}
 * @param start when it was opened
 * @param end when it was closed; nullable, not before {@code start}, and only once every thread has ended
 * @param threads at least one, with topic names unique within the case
 */
public record CustomerServiceCase(
        CustomerServiceCaseIdentifier id,
        String title,
        String briefDescription,
        PartyRoleIdentifier raisedBy,
        PartyRoleIdentifier caseManager,
        String priority,
        Instant start,
        Instant end,
        List<CommunicationThread> threads) {

    public CustomerServiceCase {
        Objects.requireNonNull(id, "id");
        Preconditions.requireNonBlank(title, "title");
        Preconditions.requireNullOrNonBlank(briefDescription, "briefDescription");
        Objects.requireNonNull(raisedBy, "raisedBy");
        Objects.requireNonNull(caseManager, "caseManager");
        Preconditions.requireNonBlank(priority, "priority");
        Objects.requireNonNull(start, "start");
        threads = List.copyOf(Objects.requireNonNull(threads, "threads"));
        if (threads.isEmpty()) {
            throw new IllegalArgumentException("§6.6 a case needs at least one thread");
        }
        Set<String> topics = new HashSet<>();
        for (CommunicationThread thread : threads) {
            if (!topics.add(thread.topicName())) {
                throw new IllegalArgumentException("§6.6 thread topic already used in this case: "
                        + thread.topicName());
            }
        }
        if (end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be before start");
        }
        if (end != null && threads.stream().anyMatch(CommunicationThread::isOpen)) {
            throw new IllegalArgumentException("§6.6 a closed case can't have open threads");
        }
    }

    public boolean isOpen() {
        return end == null;
    }

    /** The thread with this topic, if the case has one. */
    public Optional<CommunicationThread> thread(String topicName) {
        Objects.requireNonNull(topicName, "topicName");
        return threads.stream().filter(thread -> thread.topicName().equals(topicName)).findFirst();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CustomerServiceCase that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
