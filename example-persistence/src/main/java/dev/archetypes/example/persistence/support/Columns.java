package dev.archetypes.example.persistence.support;

/** Column definitions shared by the entities. */
public final class Columns {

    /**
     * An {@link java.time.Instant} to the nanosecond. Without the explicit precision H2 keeps microseconds, and an
     * instant would come back from the database different from the one saved.
     */
    public static final String INSTANT = "TIMESTAMP(9) WITH TIME ZONE";

    /** Digits kept for an amount of money: enough for any price, with room after the point for unrounded sums. */
    public static final int AMOUNT_PRECISION = 38;

    public static final int AMOUNT_SCALE = 16;

    private Columns() {}
}
