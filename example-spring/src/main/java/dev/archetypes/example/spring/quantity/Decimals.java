package dev.archetypes.example.spring.quantity;

import java.math.BigDecimal;

/** The decimals a {@code decimal(19, 9)} column can hold exactly; anything else would be rounded by the database. */
public final class Decimals {

    private Decimals() {}

    /**
     * {@code value}, if a {@code decimal(19, 9)} column holds it exactly.
     *
     * @throws IllegalArgumentException naming {@code field} if it has more than 10 digits before the point or 9 after
     */
    public static BigDecimal storable(BigDecimal value, String field) {
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > 9 || stripped.precision() - stripped.scale() > 10) {
            throw new IllegalArgumentException(field + " is kept to at most 10 digits before the point and 9 after: "
                    + value.toPlainString());
        }
        return value;
    }

    /** A stored value without the trailing zeros its column's scale adds. */
    public static BigDecimal read(BigDecimal stored) {
        BigDecimal stripped = stored.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
