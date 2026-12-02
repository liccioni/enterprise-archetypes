package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * The communications in a case about one topic (§6.6).
 *
 * <p>The book records open/closed as a status; here a thread is open while it has no {@code end}. Within a thread,
 * each communication names the one it follows on from (see {@link Communication#previous()}), so the thread is a
 * tree held as a list in the order communications were added.
 *
 * @param topicName unique within the case
 * @param briefDescription nullable
 * @param start when the thread began
 * @param end when it ended; nullable, and not before {@code start}
 * @param terminator who ended it; nullable, and only given once it has ended
 * @param communications at least one, in the order added
 */
public record CommunicationThread(
        String topicName,
        String briefDescription,
        Instant start,
        Instant end,
        PartySignature terminator,
        List<Communication> communications) {

    public CommunicationThread {
        Preconditions.requireNonBlank(topicName, "topicName");
        Preconditions.requireNullOrNonBlank(briefDescription, "briefDescription");
        Objects.requireNonNull(start, "start");
        communications = List.copyOf(Objects.requireNonNull(communications, "communications"));
        if (communications.isEmpty()) {
            throw new IllegalArgumentException("§6.6 a thread needs at least one communication");
        }
        if (end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be before start");
        }
        if (terminator != null && end == null) {
            throw new IllegalArgumentException("only an ended thread has a terminator");
        }
    }

    public boolean isOpen() {
        return end == null;
    }
}
