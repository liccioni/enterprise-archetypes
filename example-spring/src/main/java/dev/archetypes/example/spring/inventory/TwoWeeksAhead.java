package dev.archetypes.example.spring.inventory;

import dev.archetypes.inventory.CapacityManager;
import dev.archetypes.product.ServiceInstance;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The demo's capacity manager (§8.7): a slot goes on sale only once it starts within the sale horizon (14 days unless
 * {@code archetypes.slots.sale-horizon-days} says otherwise), so later slots are held
 * back for later demand, the way an airline withholds seats until close to departure. A slot that has already started
 * is never on sale. The class and bean name stay {@code twoWeeksAhead}
 * because services store their capacity manager by that name.
 */
@Component(TwoWeeksAhead.NAME)
public class TwoWeeksAhead implements CapacityManager, CapacityManagers.Described {

    public static final String NAME = "twoWeeksAhead";

    private final long horizonDays;

    public TwoWeeksAhead(@Value("${archetypes.slots.sale-horizon-days:14}") long horizonDays) {
        if (horizonDays < 1) {
            throw new IllegalArgumentException("the sale horizon must be at least one day, was " + horizonDays);
        }
        this.horizonDays = horizonDays;
    }

    @Override
    public boolean releaseServiceInstance(ServiceInstance serviceInstance, Instant at) {
        Instant start = serviceInstance.scheduledStart();
        return start.isAfter(at) && !start.isAfter(at.plus(Duration.ofDays(horizonDays)));
    }

    @Override
    public String description() {
        return "Puts a slot on sale " + horizonDays + (horizonDays == 1 ? " day" : " days") + " before it starts";
    }
}
