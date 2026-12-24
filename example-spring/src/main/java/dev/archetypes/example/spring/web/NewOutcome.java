package dev.archetypes.example.spring.web;

import dev.archetypes.crm.Outcome;
import java.util.List;

/** An actual outcome of an action (§6.7), appended to those it has; unapproved. */
record NewOutcome(String description, String reason) {

    Outcome toOutcome() {
        return new Outcome(description, reason, List.of());
    }
}
