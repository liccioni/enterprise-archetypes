package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * A named condition written in Reverse Polish Notation, evaluated against a {@link RuleContext} (§12.16–12.17).
 *
 * <p>The book's rule holds propositions and variables with empty values; here it holds only their names, so the
 * values always come from the context. The terms are type-checked when the rule is built, so a malformed rule can't
 * exist.
 *
 * @param name what the rule is called; its result is named after it
 * @param terms the steps, in Reverse Polish Notation
 */
public record Rule(String name, List<RuleTerm> terms) {

    private enum Kind { PROPOSITION, VARIABLE }

    public Rule {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(terms, "terms");
        terms = Lists.copy(terms, "terms");
        typeCheck(terms);
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    /**
     * Evaluates the rule with the facts in {@code context}, giving a proposition named after the rule.
     *
     * @throws NoSuchElementException if the context has no fact a term names
     * @throws IllegalArgumentException if a fact is not the kind the rule expects, e.g. a variable where a
     *     proposition should be, or two variables of different kinds compared
     */
    public Proposition evaluate(RuleContext context) {
        Objects.requireNonNull(context, "context");
        Deque<RuleElement> stack = new ArrayDeque<>();
        for (RuleTerm term : terms) {
            switch (term) {
                case PropositionName(String factName) -> stack.push(fact(context, factName, Proposition.class));
                case VariableName(String factName) -> stack.push(fact(context, factName, Variable.class));
                case Operator operator when operator == Operator.NOT -> stack.push(((Proposition) stack.pop()).not());
                case Operator operator -> {
                    RuleElement rhs = stack.pop();
                    RuleElement lhs = stack.pop();
                    stack.push(apply(operator, lhs, rhs));
                }
            }
        }
        return new Proposition(name, ((Proposition) stack.pop()).value());
    }

    private static Proposition apply(Operator operator, RuleElement lhs, RuleElement rhs) {
        if (operator.isQuantifier()) {
            return ((Variable) lhs).compare(operator, (Variable) rhs);
        }
        Proposition left = (Proposition) lhs;
        Proposition right = (Proposition) rhs;
        return switch (operator) {
            case AND -> left.and(right);
            case OR -> left.or(right);
            case XOR -> left.xor(right);
            default -> throw new AssertionError(operator);
        };
    }

    private static <T extends RuleElement> T fact(RuleContext context, String factName, Class<T> kind) {
        RuleElement element = context.findElement(factName)
                .orElseThrow(() -> new NoSuchElementException(
                        "context " + context.name() + " has no fact named " + factName));
        if (!kind.isInstance(element)) {
            throw new IllegalArgumentException("fact " + factName + " in context " + context.name()
                    + " should be a " + kind.getSimpleName().toLowerCase() + " but is a "
                    + element.getClass().getSimpleName());
        }
        return kind.cast(element);
    }

    /** Simulates the stack over term kinds; positions in messages count from 1. */
    private static void typeCheck(List<RuleTerm> terms) {
        if (terms.isEmpty()) {
            throw new IllegalArgumentException("a rule needs at least one term");
        }
        Deque<Kind> stack = new ArrayDeque<>();
        for (int i = 0; i < terms.size(); i++) {
            int position = i + 1;
            switch (terms.get(i)) {
                case PropositionName ignored -> stack.push(Kind.PROPOSITION);
                case VariableName ignored -> stack.push(Kind.VARIABLE);
                case Operator operator -> {
                    Kind operandKind = operator.isQuantifier() ? Kind.VARIABLE : Kind.PROPOSITION;
                    if (stack.size() < operator.arity()) {
                        throw new IllegalArgumentException(operator + " at position " + position + " needs "
                                + operator.arity() + " operand(s) but has " + stack.size());
                    }
                    for (int n = 0; n < operator.arity(); n++) {
                        if (stack.pop() != operandKind) {
                            throw new IllegalArgumentException(operator + " at position " + position
                                    + " needs " + operandKind.name().toLowerCase() + " operands");
                        }
                    }
                    stack.push(Kind.PROPOSITION);
                }
            }
        }
        if (stack.size() != 1 || stack.peek() != Kind.PROPOSITION) {
            throw new IllegalArgumentException(
                    "a rule must leave exactly one proposition, but leaves " + stack.size() + " value(s) ending in a "
                            + stack.peek().name().toLowerCase());
        }
    }

    /** Builds a rule term by term, as the book's addProposition, addVariable and addOperator do. */
    public static final class Builder {

        private final String name;
        private final List<RuleTerm> terms = new ArrayList<>();

        private Builder(String name) {
            this.name = name;
        }

        public Builder proposition(String name) {
            terms.add(new PropositionName(name));
            return this;
        }

        /** Adds a variable; whether it is a number or a date comes from the context. */
        public Builder variable(String name) {
            terms.add(new VariableName(name));
            return this;
        }

        public Builder operator(Operator operator) {
            terms.add(Objects.requireNonNull(operator, "operator"));
            return this;
        }

        /**
         * @throws IllegalArgumentException if the terms aren't a well-formed rule
         */
        public Rule build() {
            return new Rule(name, terms);
        }
    }
}
