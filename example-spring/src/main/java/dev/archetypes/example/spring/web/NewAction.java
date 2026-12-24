package dev.archetypes.example.spring.web;

import dev.archetypes.crm.Action;
import dev.archetypes.crm.ActionStatus;
import dev.archetypes.party.PartyManager;
import java.time.Instant;
import java.util.List;

/**
 * An action to take on a communication (§6.7): pending from now, with its pending outcome; with a reason and the
 * party that initiated it, by identifier, if given. The initiator signs now, giving the action's reason.
 */
record NewAction(String description, String reason, String initiator) {

    /** @throws java.util.NoSuchElementException if the initiator isn't a party */
    Action toAction(PartyManager parties, Instant now) {
        Action pending = Action.pending(description, now);
        return new Action(pending.description(), reason, ActionStatus.PENDING, now, null,
                CaseController.signature(parties, initiator, now, reason), List.of(), List.of(),
                pending.actualOutcomes());
    }
}
