package dev.archetypes.product;

/**
 * Where the delivery of a {@link ServiceInstance} has got to (§7.26, Table 7.12); its transitions are those of
 * Figure 7.25.
 */
public enum ServiceDeliveryStatus {
    SCHEDULED,
    EXECUTING,
    CANCELLED,
    COMPLETED;

    /** Whether delivery has ended here, so no further transition is possible. */
    public boolean isFinal() {
        return this == CANCELLED || this == COMPLETED;
    }
}
