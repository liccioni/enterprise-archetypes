package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import java.util.Objects;
import java.util.Set;

/**
 * How a party uses one of its addresses, e.g. "home" or "billing" (§4.10).
 *
 * <p>The book draws this as an association class between Party and Address; here it holds the address itself,
 * because a party holds a list of these rather than a list of bare addresses.
 *
 * @param address the address
 * @param uses at least one purpose
 */
public record AddressProperties(Address address, Set<String> uses) {

    public AddressProperties {
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(uses, "uses");
        uses = Set.copyOf(uses);
        if (uses.isEmpty()) {
            throw new IllegalArgumentException("uses must have at least one purpose");
        }
        uses.forEach(use -> Preconditions.requireNonBlank(use, "uses"));
    }
}
