package dev.archetypes.quantity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * How to round an amount (§10.10.3, Table 10.7). Each strategy needs its own attributes: the step strategies need
 * {@code roundingStep}, {@code ROUND} needs {@code numberOfDigits} and {@code roundingDigit}, and the rest need
 * {@code numberOfDigits}. Attributes a strategy doesn't use are ignored.
 *
 * @param strategy the kind of rounding
 * @param numberOfDigits nullable; places after the point to keep, or before it if negative (-1 rounds to tens)
 * @param roundingDigit nullable; 0–9, compared with the first discarded digit by {@code ROUND}
 * @param roundingStep nullable; positive, the multiple the step strategies round to
 */
public record RoundingPolicy(
        RoundingStrategy strategy, Integer numberOfDigits, Integer roundingDigit, BigDecimal roundingStep) {

    public RoundingPolicy {
        Objects.requireNonNull(strategy, "strategy");
        if (strategy.byStep()) {
            if (roundingStep == null || roundingStep.signum() <= 0) {
                throw new IllegalArgumentException(strategy + " needs a positive roundingStep");
            }
        } else if (numberOfDigits == null) {
            throw new IllegalArgumentException(strategy + " needs numberOfDigits");
        }
        if (strategy == RoundingStrategy.ROUND && (roundingDigit == null || roundingDigit < 0 || roundingDigit > 9)) {
            throw new IllegalArgumentException("ROUND needs a roundingDigit from 0 to 9");
        }
    }

    public static RoundingPolicy roundUp(int numberOfDigits) {
        return new RoundingPolicy(RoundingStrategy.ROUND_UP, numberOfDigits, null, null);
    }

    public static RoundingPolicy roundDown(int numberOfDigits) {
        return new RoundingPolicy(RoundingStrategy.ROUND_DOWN, numberOfDigits, null, null);
    }

    /** Rounds half-up when {@code roundingDigit} is 5, the usual choice. */
    public static RoundingPolicy round(int numberOfDigits, int roundingDigit) {
        return new RoundingPolicy(RoundingStrategy.ROUND, numberOfDigits, roundingDigit, null);
    }

    public static RoundingPolicy roundUpByStep(BigDecimal roundingStep) {
        return new RoundingPolicy(RoundingStrategy.ROUND_UP_BY_STEP, null, null, roundingStep);
    }

    public static RoundingPolicy roundDownByStep(BigDecimal roundingStep) {
        return new RoundingPolicy(RoundingStrategy.ROUND_DOWN_BY_STEP, null, null, roundingStep);
    }

    public static RoundingPolicy roundTowardsPositive(int numberOfDigits) {
        return new RoundingPolicy(RoundingStrategy.ROUND_TOWARDS_POSITIVE, numberOfDigits, null, null);
    }

    public static RoundingPolicy roundTowardsNegative(int numberOfDigits) {
        return new RoundingPolicy(RoundingStrategy.ROUND_TOWARDS_NEGATIVE, numberOfDigits, null, null);
    }

    /** Rounds {@code amount} by this policy. Digit strategies return a scale of at least 0, so 140 not 1.4E+2. */
    public BigDecimal apply(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        return switch (strategy) {
            case ROUND_UP -> toDigits(amount, RoundingMode.UP);
            case ROUND_DOWN -> toDigits(amount, RoundingMode.DOWN);
            case ROUND_TOWARDS_POSITIVE -> toDigits(amount, RoundingMode.CEILING);
            case ROUND_TOWARDS_NEGATIVE -> toDigits(amount, RoundingMode.FLOOR);
            case ROUND -> toDigits(amount, firstDiscardedDigit(amount) >= roundingDigit ? RoundingMode.UP : RoundingMode.DOWN);
            case ROUND_UP_BY_STEP -> toStep(amount, true);
            case ROUND_DOWN_BY_STEP -> toStep(amount, false);
        };
    }

    private BigDecimal toDigits(BigDecimal amount, RoundingMode mode) {
        BigDecimal rounded = amount.setScale(numberOfDigits, mode);
        return numberOfDigits < 0 ? rounded.setScale(0) : rounded;
    }

    private int firstDiscardedDigit(BigDecimal amount) {
        BigDecimal shifted = amount.abs().movePointRight(numberOfDigits);
        BigDecimal fraction = shifted.subtract(shifted.setScale(0, RoundingMode.DOWN));
        return fraction.movePointRight(1).intValue();
    }

    private BigDecimal toStep(BigDecimal amount, boolean awayFromZero) {
        BigDecimal steps = amount.divideToIntegralValue(roundingStep);
        if (awayFromZero && amount.compareTo(steps.multiply(roundingStep)) != 0) {
            steps = steps.add(BigDecimal.valueOf(amount.signum()));
        }
        return steps.multiply(roundingStep).setScale(Math.max(roundingStep.scale(), 0), RoundingMode.UNNECESSARY);
    }
}
