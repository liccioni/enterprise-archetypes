package dev.archetypes.common;

import java.time.Instant;
import java.util.Objects;

/**
 * The period during which something holds (§4.7 and elsewhere).
 *
 * <p>The book gives types a {@code validFrom}/{@code validTo} pair; here they are one value. Either end may be
 * {@code null}, meaning open-ended. The start is inclusive and the end exclusive.
 *
 * @param validFrom first instant of the period, or {@code null} if it has no start
 * @param validTo first instant after the period, or {@code null} if it has no end
 */
public record ValidityPeriod(Instant validFrom, Instant validTo) {

    /** A period with no start and no end. */
    public static final ValidityPeriod ALWAYS = new ValidityPeriod(null, null);

    public ValidityPeriod {
        if (validFrom != null && validTo != null && !validFrom.isBefore(validTo)) {
            throw new IllegalArgumentException("validTo must be after validFrom");
        }
    }

    /** A period that starts at {@code validFrom} and never ends. */
    public static ValidityPeriod from(Instant validFrom) {
        return new ValidityPeriod(Objects.requireNonNull(validFrom, "validFrom"), null);
    }

    /** A period from {@code validFrom} (inclusive) to {@code validTo} (exclusive). */
    public static ValidityPeriod between(Instant validFrom, Instant validTo) {
        return new ValidityPeriod(
                Objects.requireNonNull(validFrom, "validFrom"), Objects.requireNonNull(validTo, "validTo"));
    }

    public boolean contains(Instant instant) {
        Objects.requireNonNull(instant, "instant");
        return (validFrom == null || !instant.isBefore(validFrom))
                && (validTo == null || instant.isBefore(validTo));
    }

    /** Whether some instant lies in both periods. An open end extends forever; the end is exclusive. */
    public boolean overlaps(ValidityPeriod other) {
        Objects.requireNonNull(other, "other");
        return (validFrom == null || other.validTo == null || validFrom.isBefore(other.validTo))
                && (other.validFrom == null || validTo == null || other.validFrom.isBefore(validTo));
    }
}
