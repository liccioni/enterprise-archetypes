package dev.archetypes.rule;

import java.io.Serial;

/**
 * Infix text that {@link RuleParser} can't read as a rule (§12.16). The message says what was expected and what
 * was found; {@link #column()} says where.
 */
public final class RuleSyntaxException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int column;

    RuleSyntaxException(String message, int column) {
        super(message);
        this.column = column;
    }

    /** The 1-based column of the character or token at fault; one past the end for a premature end of input. */
    public int column() {
        return column;
    }
}
