package dev.archetypes.example.spring.inventory;

import dev.archetypes.inventory.CapacityManager;
import dev.archetypes.product.ServiceInstance;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * The demo's capacity manager (§8.7): a slot goes on sale only once it starts within 14 days, so later slots are held
 * back for later demand, the way an airline withholds seats until close to departure. A slot that has already started
 * is never on sale.
 */
@Component(TwoWeeksAhead.NAME)
public class TwoWeeksAhead implements CapacityManager, CapacityManagers.Described {

    public static final String NAME = "twoWeeksAhead";

    private static final Duration HORIZON = Duration.ofDays(14);

    @Override
    public boolean releaseServiceInstance(ServiceInstance serviceInstance, Instant at) {
        Instant start = serviceInstance.scheduledStart();
        return start.isAfter(at) && !start.isAfter(at.plus(HORIZON));
    }

    @Override
    public String description() {
        return "Puts a slot on sale 14 days before it starts";
    }
}
