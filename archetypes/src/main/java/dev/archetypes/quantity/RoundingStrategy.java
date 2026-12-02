package dev.archetypes.quantity;

/** The kind of rounding a {@link RoundingPolicy} applies (§10.10.3, Table 10.8). */
public enum RoundingStrategy {
    /** Away from zero, to {@code numberOfDigits}. */
    ROUND_UP,
    /** Towards zero (truncation), to {@code numberOfDigits}. */
    ROUND_DOWN,
    /** Away from zero if the first discarded digit is at least {@code roundingDigit}, otherwise towards zero. */
    ROUND,
    /** Away from zero, to a multiple of {@code roundingStep}. */
    ROUND_UP_BY_STEP,
    /** Towards zero, to a multiple of {@code roundingStep}. */
    ROUND_DOWN_BY_STEP,
    /** Up for positive numbers, down for negative ones (ceiling), to {@code numberOfDigits}. */
    ROUND_TOWARDS_POSITIVE,
    /** Down for positive numbers, up for negative ones (floor), to {@code numberOfDigits}. */
    ROUND_TOWARDS_NEGATIVE;

    boolean byStep() {
        return this == ROUND_UP_BY_STEP || this == ROUND_DOWN_BY_STEP;
    }
}
