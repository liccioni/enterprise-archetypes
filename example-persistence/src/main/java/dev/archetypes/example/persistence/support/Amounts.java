package dev.archetypes.example.persistence.support;

import java.math.BigDecimal;

/**
 * Moves amounts in and out of {@code DECIMAL(38, 16)} columns. The column pads the scale, so an amount comes back
 * with its trailing zeros stripped: equal by {@code compareTo}, as {@link dev.archetypes.money.Money#equals} compares.
 * An amount the column can't hold exactly is refused rather than rounded.
 */
public final class Amounts {

    private Amounts() {}

    public static BigDecimal toColumn(BigDecimal amount) {
        if (amount.stripTrailingZeros().scale() > Columns.AMOUNT_SCALE
                || amount.precision() - amount.scale() > Columns.AMOUNT_PRECISION - Columns.AMOUNT_SCALE) {
            throw new IllegalArgumentException("amount " + amount.toPlainString() + " doesn't fit DECIMAL("
                    + Columns.AMOUNT_PRECISION + ", " + Columns.AMOUNT_SCALE + ")");
        }
        return amount;
    }

    public static BigDecimal fromColumn(BigDecimal column) {
        BigDecimal stripped = column.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
