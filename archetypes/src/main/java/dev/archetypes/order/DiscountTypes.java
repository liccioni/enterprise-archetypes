package dev.archetypes.order;

import dev.archetypes.rule.RuleContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The discount types a business offers, kept by name (§9.17).
 *
 * <p>The book has the OrderManager keep them; they are separate here so that {@link OrderManager} stays a store of
 * orders and a host can keep its discount types however it likes. Not thread-safe.
 */
public final class DiscountTypes {

    private final Map<String, DiscountType> types = new LinkedHashMap<>();

    /** @throws IllegalArgumentException if a type with that name is already kept */
    public void addDiscountType(DiscountType type) {
        Objects.requireNonNull(type, "type");
        if (types.putIfAbsent(type.name(), type) != null) {
            throw new IllegalArgumentException("§9.17 a discount type named " + type.name() + " is already kept");
        }
    }

    /** @return false if no type had that name */
    public boolean removeDiscountType(String name) {
        return types.remove(Objects.requireNonNull(name, "name")) != null;
    }

    public Optional<DiscountType> findDiscountType(String name) {
        return Optional.ofNullable(types.get(Objects.requireNonNull(name, "name")));
    }

    /** The types in the order they were added. */
    public List<DiscountType> discountTypes() {
        return List.copyOf(types.values());
    }

    /**
     * Every discount whose type's rules hold for {@code context}, in the order the types were added; record the ones
     * to give with a {@link DiscountEvent}.
     *
     * @throws java.util.NoSuchElementException if a rule names a fact the context lacks
     */
    public List<Discount> discountsFor(RuleContext context) {
        Objects.requireNonNull(context, "context");
        List<Discount> offered = new ArrayList<>();
        for (DiscountType type : types.values()) {
            type.discountFor(context).ifPresent(offered::add);
        }
        return List.copyOf(offered);
    }
}
