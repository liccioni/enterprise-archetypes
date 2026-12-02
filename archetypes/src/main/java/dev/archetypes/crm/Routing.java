package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;

/**
 * What makes a communication between two customer service representatives a routing (§6.5).
 *
 * <p>The book makes CommunicationRouting a subclass of Communication; here it is an optional part of one.
 *
 * @param reason why the communication was passed on
 * @param isEscalation whether it was passed up, e.g. to a supervisor
 */
public record Routing(String reason, boolean isEscalation) {

    public Routing {
        Preconditions.requireNonBlank(reason, "reason");
    }
}
