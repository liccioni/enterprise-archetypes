package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * A named condition written in Reverse Polish Notation, evaluated against a {@link RuleContext} (§12.16–12.17).
 *
 * <p>The book's rule holds propositions and variables with empty values; here it holds only their names, so the
 * values always come from the context. As an extension, a rule may also hold fixed {@link Literal} values, such as a
 * threshold. The terms are type-checked when the rule is built, so a malformed rule can't exist.
 *
 * @param name what the rule is called; its result is named after it
 * @param terms the steps, in Reverse Polish Notation
 */
public record Rule(String name, List<RuleTerm> terms) {

    private enum Kind { PROPOSITION, VARIABLE }

    /** What the type checker knows about a stack entry: its kind, and the literal if it is one. */
    private record Operand(Kind kind, Literal literal) {}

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
     * @throws MissingFactException if the context has no fact a term names
     * @throws IllegalArgumentException if a fact is not the kind the rule expects, e.g. a variable where a
     *     proposition should be, or two variables of different kinds compared
     */
    public Proposition evaluate(RuleContext context) {
        return explain(context).result();
    }

    /**
     * Evaluates the rule as {@link #evaluate} does, recording each term's value on the way.
     *
     * @throws MissingFactException if the context has no fact a term names
     * @throws IllegalArgumentException as {@link #evaluate} does
     */
    public RuleExplanation explain(RuleContext context) {
        Objects.requireNonNull(context, "context");
        Deque<RuleElement> stack = new ArrayDeque<>();
        List<RuleExplanation.Step> steps = new ArrayList<>(terms.size());
        for (RuleTerm term : terms) {
            switch (term) {
                case PropositionName(String factName) -> stack.push(fact(context, factName, Proposition.class));
                case VariableName(String factName) -> stack.push(fact(context, factName, Variable.class));
                case Literal literal -> stack.push(literal.asVariable());
                case Operator operator when operator == Operator.NOT -> stack.push(((Proposition) stack.pop()).not());
                case Operator operator -> {
                    RuleElement rhs = stack.pop();
                    RuleElement lhs = stack.pop();
                    stack.push(apply(operator, lhs, rhs));
                }
            }
            steps.add(new RuleExplanation.Step(steps.size() + 1, term, stack.peek()));
        }
        return new RuleExplanation(new Proposition(name, ((Proposition) stack.pop()).value()), steps);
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
                .orElseThrow(() -> new MissingFactException(context.name(), factName));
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
        Deque<Operand> stack = new ArrayDeque<>();
        for (int i = 0; i < terms.size(); i++) {
            int position = i + 1;
            switch (terms.get(i)) {
                case PropositionName ignored -> stack.push(new Operand(Kind.PROPOSITION, null));
                case VariableName ignored -> stack.push(new Operand(Kind.VARIABLE, null));
                case Literal literal -> stack.push(new Operand(Kind.VARIABLE, literal));
                case Operator operator -> {
                    Kind operandKind = operator.isQuantifier() ? Kind.VARIABLE : Kind.PROPOSITION;
                    if (stack.size() < operator.arity()) {
                        throw new IllegalArgumentException(operator + " at position " + position + " needs "
                                + operator.arity() + " operand(s) but has " + stack.size());
                    }
                    List<Literal> literals = new ArrayList<>();
                    for (int n = 0; n < operator.arity(); n++) {
                        Operand operand = stack.pop();
                        if (operand.kind() != operandKind) {
                            throw new IllegalArgumentException(operator + " at position " + position
                                    + " needs " + operandKind.name().toLowerCase() + " operands");
                        }
                        if (operand.literal() != null) {
                            literals.add(operand.literal());
                        }
                    }
                    if (literals.size() == 2 && literals.get(0).getClass() != literals.get(1).getClass()) {
                        throw new IllegalArgumentException(operator + " at position " + position
                                + " compares literals of different kinds");
                    }
                    stack.push(new Operand(Kind.PROPOSITION, null));
                }
            }
        }
        if (stack.size() != 1 || stack.peek().kind() != Kind.PROPOSITION) {
            throw new IllegalArgumentException(
                    "a rule must leave exactly one proposition, but leaves " + stack.size() + " value(s) ending in a "
                            + stack.peek().kind().name().toLowerCase());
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

        /** Adds a fixed number (an extension: the book's rules have no literals). */
        public Builder number(BigDecimal value) {
            terms.add(new NumberLiteral(value));
            return this;
        }

        /** Adds a fixed whole number (an extension: the book's rules have no literals). */
        public Builder number(long value) {
            return number(BigDecimal.valueOf(value));
        }

        /** Adds a fixed point in time (an extension: the book's rules have no literals). */
        public Builder date(Instant value) {
            terms.add(new DateLiteral(value));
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
