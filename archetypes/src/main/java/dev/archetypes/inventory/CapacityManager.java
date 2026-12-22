package dev.archetypes.inventory;

import dev.archetypes.product.ServiceInstance;
import java.time.Instant;

/**
 * Decides which deliveries of a service are released for sale, so that a business can hold capacity back for later,
 * more profitable demand, e.g. an airline withholding seats until close to departure (§8.7).
 *
 * <p>The book makes this "really just an interface" for the business's own capacity management, which is often rule
 * based; the library supplies none. Its {@code releaseServiceInstance(serviceInstance)} gains the time of asking here,
 * since capacity is constrained as a function of time. An implementation that needs to know how much is already
 * reserved may look at the {@link Inventory} it belongs to.
 */
@FunctionalInterface
public interface CapacityManager {

    /**
     * Whether {@code serviceInstance}, a scheduled delivery in stock and not reserved, may be sold at {@code at}.
     */
    boolean releaseServiceInstance(ServiceInstance serviceInstance, Instant at);
}
