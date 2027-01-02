package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.Requests;
import java.time.Instant;

/**
 * A request to schedule slots of a service (Phase 16b): {@code count} slots of {@code minutes} each, the first at
 * {@code start} and one every {@code everyMinutes} (default: back to back).
 */
record NewSlots(Instant start, int minutes, int count, Integer everyMinutes) {

    static final int MOST_AT_ONCE = 200;
    static final int LONGEST_MINUTES = 24 * 60;

    /**
     * How far apart the slots start, in minutes, once the bounds are checked.
     *
     * @throws IllegalArgumentException (400) if any is out of them
     */
    int checkedEvery() {
        Requests.required(start, "start");
        if (count < 1 || count > MOST_AT_ONCE) {
            throw new IllegalArgumentException("count must be from 1 to " + MOST_AT_ONCE + ": " + count);
        }
        if (minutes < 1 || minutes > LONGEST_MINUTES) {
            throw new IllegalArgumentException("minutes must be from 1 to " + LONGEST_MINUTES + ": " + minutes);
        }
        int every = everyMinutes == null ? minutes : everyMinutes;
        if (every < minutes) {
            throw new IllegalArgumentException("slots can't overlap: everyMinutes " + every
                    + " is less than minutes " + minutes);
        }
        return every;
    }
}
