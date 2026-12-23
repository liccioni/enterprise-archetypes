package dev.archetypes.rule;

import java.util.List;
import java.util.Objects;

/**
 * Why a rule gave its result: one step per term, in the rule's Reverse Polish order (§12.6), each with the value the
 * term left on the stack. A name's step holds the fact, a literal's the variable it stands for, an operator's its
 * result, so a reader can see which part of the rule made it true or false. An extension: the book's evaluate gives
 * only the result.
 *
 * @param result what {@link Rule#evaluate} gives for the same context
 * @param steps one per term, in order
 */
public record RuleExplanation(Proposition result, List<Step> steps) {

    public RuleExplanation {
        Objects.requireNonNull(result, "result");
        steps = Lists.copy(steps, "steps");
    }

    /**
     * One term and the value it left on the stack.
     *
     * @param position the term's place in the rule, counted from 1
     * @param term the term
     * @param value the proposition or variable it left
     */
    public record Step(int position, RuleTerm term, RuleElement value) {

        public Step {
            if (position < 1) {
                throw new IllegalArgumentException("a step's position counts from 1 but is " + position);
            }
            Objects.requireNonNull(term, "term");
            Objects.requireNonNull(value, "value");
        }
    }
}
