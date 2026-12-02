package dev.archetypes.quantity;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;

/**
 * An amount measured in a unit (§10.10), e.g. 1 kg.
 *
 * <p>Operations return new quantities and never change their operands (§10.10.1). Division keeps 34 significant
 * digits ({@link MathContext#DECIMAL128}); round with {@link #round} before presenting a result. Two quantities are
 * {@code equals} when their amounts are equal by value (so 1.0 m equals 1.00 m) and their metrics are equal, unlike a
 * record's default, which would count the amount's scale.
 *
 * @param amount the number
 * @param metric the unit it is measured in (the book's {@code getMetric()})
 */
public record Quantity(BigDecimal amount, Unit metric) {

    public Quantity {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(metric, "metric");
    }

    /** @throws IllegalArgumentException (§10.10.1) if the metrics differ */
    public Quantity add(Quantity other) {
        requireSameMetric(other, "§10.10.1");
        return new Quantity(amount.add(other.amount), metric);
    }

    /** @throws IllegalArgumentException (§10.10.1) if the metrics differ */
    public Quantity subtract(Quantity other) {
        requireSameMetric(other, "§10.10.1");
        return new Quantity(amount.subtract(other.amount), metric);
    }

    public Quantity multiply(BigDecimal multiplier) {
        return new Quantity(amount.multiply(Objects.requireNonNull(multiplier, "multiplier")), metric);
    }

    /** The product, in the unit {@code metric × other.metric} (Table 10.5). */
    public Quantity multiply(Quantity other) {
        return new Quantity(amount.multiply(other.amount), metric.times(other.metric));
    }

    /** @throws ArithmeticException if {@code divisor} is zero */
    public Quantity divide(BigDecimal divisor) {
        return new Quantity(amount.divide(Objects.requireNonNull(divisor, "divisor"), MathContext.DECIMAL128), metric);
    }

    /**
     * The quotient, in the unit {@code metric ÷ other.metric} (Table 10.5).
     *
     * @throws ArithmeticException if {@code other}'s amount is zero
     */
    public Quantity divide(Quantity other) {
        return new Quantity(amount.divide(other.amount, MathContext.DECIMAL128), metric.per(other.metric));
    }

    public Quantity round(RoundingPolicy policy) {
        return new Quantity(policy.apply(amount), metric);
    }

    /** @throws IllegalArgumentException (§10.10.2) if the metrics differ */
    public boolean equalTo(Quantity other) {
        return compare(other) == 0;
    }

    /** @throws IllegalArgumentException (§10.10.2) if the metrics differ */
    public boolean greaterThan(Quantity other) {
        return compare(other) > 0;
    }

    /** @throws IllegalArgumentException (§10.10.2) if the metrics differ */
    public boolean lessThan(Quantity other) {
        return compare(other) < 0;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Quantity other && metric.equals(other.metric) && amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros(), metric);
    }

    private int compare(Quantity other) {
        requireSameMetric(other, "§10.10.2");
        return amount.compareTo(other.amount);
    }

    private void requireSameMetric(Quantity other, String section) {
        Objects.requireNonNull(other, "other");
        if (!metric.equals(other.metric)) {
            throw new IllegalArgumentException(
                    section + " quantities must be in the same metric: " + metric.name() + " and " + other.metric.name());
        }
    }
}
