package dev.archetypes.product;

import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.Objects;

/**
 * A kind of service the business sells, such as a haircut: a product type whose instances are deliveries of a
 * process rather than things (§7.25–7.26, Table 7.11).
 *
 * <p>The book makes this a subclass of ProductType; {@code ProductType} is a record, so a service type wraps one
 * instead. Like the product type it wraps, it equals any other version with the same identifier.
 *
 * @param type the product type it is, with its identifier, name, features and prices
 * @param periodOfOperation when the service is available; null means {@link ValidityPeriod#ALWAYS}
 */
public record ServiceType(ProductType type, ValidityPeriod periodOfOperation) {

    public ServiceType {
        Objects.requireNonNull(type, "type");
        periodOfOperation = periodOfOperation == null ? ValidityPeriod.ALWAYS : periodOfOperation;
    }

    /** A service type that is always available. */
    public ServiceType(ProductType type) {
        this(type, null);
    }

    /** The identifier of the product type it is. */
    public ProductIdentifier id() {
        return type.id();
    }

    /** Whether the service is available at {@code instant}. */
    public boolean isAvailableAt(Instant instant) {
        return periodOfOperation.contains(instant);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ServiceType that && type.equals(that.type);
    }

    @Override
    public int hashCode() {
        return type.hashCode();
    }
}
