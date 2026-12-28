package dev.archetypes.example.spring.inventory;

import java.util.Locale;

/**
 * How orders reach the stock, chosen at startup with {@code archetypes.inventory.wiring} (Phase 16): {@code direct},
 * the default, has the order controller call {@link OrderStock}; {@code events} has it publish
 * {@link OrderAdded}/{@link OrderEventProcessed} for {@link OrderStockListener} to apply. Both run in one transaction.
 */
public enum StockWiring {
    DIRECT,
    EVENTS;

    public static final String PROPERTY = "archetypes.inventory.wiring";

    /** @throws IllegalArgumentException for anything but {@code direct} or {@code events}, any case */
    public static StockWiring parse(String value) {
        for (StockWiring wiring : values()) {
            if (wiring.label().equalsIgnoreCase(value.strip())) {
                return wiring;
            }
        }
        throw new IllegalArgumentException(PROPERTY + " must be direct or events: " + value);
    }

    /** {@code direct} or {@code events}, as the property and {@code /api/about} spell it. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }
}
