package dev.archetypes.example.kitchen;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * "Now" for the kitchen: the app's {@link Clock} bean if it has one (tests put a fixed one in), otherwise the system
 * clock in UTC. Business dates are read in a site's own time zone.
 */
@Component
public class KitchenClock {

    private final Clock clock;

    public KitchenClock(ObjectProvider<Clock> clock) {
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    public Instant now() {
        return clock.instant();
    }

    /** The date it is now in {@code zone}. */
    public LocalDate today(ZoneId zone) {
        return LocalDate.ofInstant(now(), zone);
    }
}
