package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.product.ServiceInstance;
import java.time.Instant;

/**
 * A step in a slot's life (Phase 16b, §7.26, Figure 7.25): {@code RESCHEDULE} to {@code start}–{@code end},
 * {@code START}, {@code COMPLETE} or {@code CANCEL}, taken at the moment it is asked.
 */
record NewSlotEvent(String type, Instant start, Instant end) {

    static final String TYPES = "RESCHEDULE, START, COMPLETE or CANCEL";

    /**
     * {@code slot} after this step at {@code now}.
     *
     * @throws IllegalArgumentException (400) for an unknown type or a reschedule without times
     * @throws dev.archetypes.common.RuleViolationException (409) if Figure 7.25 doesn't allow the step
     */
    ServiceInstance applyTo(ServiceInstance slot, Instant now) {
        String step = Requests.required(type, "type");
        if (step.equals("RESCHEDULE")) {
            Instant from = Requests.required(start, "start");
            if (from.isBefore(now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES))) { // a picker sends whole minutes
                throw new IllegalArgumentException("a slot can't be rescheduled to start in the past: " + from);
            }
            return slot.reschedule(from, Requests.required(end, "end"));
        }
        if (step.equals("START")) {
            return slot.execute(now);
        }
        if (step.equals("COMPLETE")) {
            return slot.complete(now);
        }
        if (step.equals("CANCEL")) {
            return slot.cancel(now);
        }
        throw new IllegalArgumentException("type must be " + TYPES + ": " + step);
    }
}
