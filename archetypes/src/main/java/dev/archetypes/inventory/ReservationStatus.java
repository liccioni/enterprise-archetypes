package dev.archetypes.inventory;

/**
 * Whether an instance in stock is free to be reserved (§8.9).
 *
 * <p>The book puts the status on each product instance; here the inventory works it out, so instances stay values.
 */
public enum ReservationStatus {
    AVAILABLE,
    RESERVED
}
