package dev.archetypes.rule;

import java.util.Objects;

/**
 * A named value that can be compared with another of the same kind to give a {@link Proposition} (§12.14).
 *
 * <p>The book's Variable holds a string; here a variable is a {@link NumberVariable} or a {@link DateVariable}, so
 * {@code 10} compares above {@code 9} and a number can't be compared with a date.
 */
public sealed interface Variable extends RuleElement permits NumberVariable, DateVariable {

    /**
     * Compares this variable with {@code rhs}, giving a proposition named {@code "(lhs QUANTIFIER rhs)"}.
     *
     * @throws IllegalArgumentException if {@code quantifier} isn't one of the six comparisons, or if the two
     *     variables are of different kinds
     */
    default Proposition compare(Operator quantifier, Variable rhs) {
        Objects.requireNonNull(quantifier, "quantifier");
        Objects.requireNonNull(rhs, "rhs");
        if (!quantifier.isQuantifier()) {
            throw new IllegalArgumentException(quantifier + " is not a quantifier");
        }
        int order = switch (this) {
            case NumberVariable lhs when rhs instanceof NumberVariable other -> lhs.value().compareTo(other.value());
            case DateVariable lhs when rhs instanceof DateVariable other -> lhs.value().compareTo(other.value());
            default -> throw new IllegalArgumentException(
                    "can't compare " + name() + " with " + rhs.name() + ": they are different kinds of variable");
        };
        boolean value = switch (quantifier) {
            case EQUAL_TO -> order == 0;
            case NOT_EQUAL_TO -> order != 0;
            case GREATER_THAN -> order > 0;
            case LESS_THAN -> order < 0;
            case GREATER_THAN_OR_EQUAL_TO -> order >= 0;
            case LESS_THAN_OR_EQUAL_TO -> order <= 0;
            case AND, OR, XOR, NOT -> throw new AssertionError(quantifier);
        };
        return new Proposition("(" + name() + " " + quantifier.name() + " " + rhs.name() + ")", value);
    }

    default Proposition equalTo(Variable rhs) {
        return compare(Operator.EQUAL_TO, rhs);
    }

    default Proposition notEqualTo(Variable rhs) {
        return compare(Operator.NOT_EQUAL_TO, rhs);
    }

    default Proposition greaterThan(Variable rhs) {
        return compare(Operator.GREATER_THAN, rhs);
    }

    default Proposition lessThan(Variable rhs) {
        return compare(Operator.LESS_THAN, rhs);
    }

    default Proposition greaterThanOrEqualTo(Variable rhs) {
        return compare(Operator.GREATER_THAN_OR_EQUAL_TO, rhs);
    }

    default Proposition lessThanOrEqualTo(Variable rhs) {
        return compare(Operator.LESS_THAN_OR_EQUAL_TO, rhs);
    }
}
