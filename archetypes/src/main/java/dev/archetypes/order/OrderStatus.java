package dev.archetypes.order;

/** Where an order is in its lifecycle (§9.12); derived from the lifecycle events it has accepted. */
public enum OrderStatus {
    INITIALIZING,
    OPEN,
    CLOSED,
    CANCELLED
}
