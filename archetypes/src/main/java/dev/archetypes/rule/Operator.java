package dev.archetypes.rule;

import java.util.Arrays;

/**
 * The four Boolean operators and six quantifiers a rule can use (§12.12).
 *
 * <p>The book spells them as single words, e.g. {@code "EQUALTO"}; {@link #bookName()} and
 * {@link #fromBookName(String)} translate.
 */
public enum Operator implements RuleTerm {
    AND(2, false, "AND"),
    OR(2, false, "OR"),
    XOR(2, false, "XOR"),
    NOT(1, false, "NOT"),
    EQUAL_TO(2, true, "EQUALTO"),
    NOT_EQUAL_TO(2, true, "NOTEQUALTO"),
    GREATER_THAN(2, true, "GREATERTHAN"),
    LESS_THAN(2, true, "LESSTHAN"),
    GREATER_THAN_OR_EQUAL_TO(2, true, "GREATERTHANOREQUALTO"),
    LESS_THAN_OR_EQUAL_TO(2, true, "LESSTHANOREQUALTO");

    private final int arity;
    private final boolean quantifier;
    private final String bookName;

    Operator(int arity, boolean quantifier, String bookName) {
        this.arity = arity;
        this.quantifier = quantifier;
        this.bookName = bookName;
    }

    /** How many operands the operator takes: 1 for NOT, 2 for every other. */
    public int arity() {
        return arity;
    }

    /** True for the six comparisons, which take two variables and give a proposition. */
    public boolean isQuantifier() {
        return quantifier;
    }

    /** The book's spelling, e.g. {@code "LESSTHANOREQUALTO"}. */
    public String bookName() {
        return bookName;
    }

    /**
     * Returns the operator the book spells {@code bookName}.
     *
     * @throws IllegalArgumentException if no operator has that name
     */
    public static Operator fromBookName(String bookName) {
        return Arrays.stream(values())
                .filter(operator -> operator.bookName.equals(bookName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no operator named " + bookName));
    }
}
