package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tuple;

/** §12.16: printing a generated expression tree to infix and parsing it gives the tree's own postfix. */
class RuleParserProperties {

    private sealed interface Expr {}

    private record Prop(String name) implements Expr {}

    /** A comparison; {@code spelling} picks the symbol, the book's word or the enum name. */
    private record Compare(Operator quantifier, RuleTerm lhs, RuleTerm rhs, int spelling) implements Expr {}

    private record Not(Expr operand) implements Expr {}

    private record Binary(Operator operator, Expr lhs, Expr rhs) implements Expr {}

    private static final Map<Operator, String> SYMBOLS = Map.of(
            Operator.EQUAL_TO, "=",
            Operator.NOT_EQUAL_TO, "!=",
            Operator.GREATER_THAN, ">",
            Operator.LESS_THAN, "<",
            Operator.GREATER_THAN_OR_EQUAL_TO, ">=",
            Operator.LESS_THAN_OR_EQUAL_TO, "<=");

    /** Every keyword spelling, so generated names can start with one without being one. */
    private static final Set<String> KEYWORDS = Stream.concat(
                    Stream.of(Operator.values()).map(Operator::name), Stream.of(Operator.values()).map(Operator::bookName))
            .collect(Collectors.toUnmodifiableSet());

    private static final List<String> SPACES = List.of(" ", "  ", "\t", "\n", " \r\n ");

    @Property
    void minimallyParenthesisedInfixParsesToThePostfix(@ForAll("expressions") Expr expr, @ForAll Random random) {
        String infix = new Printer(random).minimal(expr);
        assertThat(RuleParser.parse("r", infix).terms()).as(infix).isEqualTo(postfix(expr));
    }

    @Property
    void fullyParenthesisedInfixParsesToThePostfix(@ForAll("expressions") Expr expr, @ForAll Random random) {
        String infix = new Printer(random).full(expr);
        assertThat(RuleParser.parse("r", infix).terms()).as(infix).isEqualTo(postfix(expr));
    }

    @Provide
    Arbitrary<Expr> expressions() {
        return expression();
    }

    private static Arbitrary<Expr> expression() {
        return Arbitraries.frequencyOf(
                Tuple.of(3, names().map(Prop::new)),
                Tuple.of(3, comparisons()),
                Tuple.of(1, Arbitraries.lazy(RuleParserProperties::expression).map(Not::new)),
                Tuple.of(2, Combinators.combine(
                                Arbitraries.of(Operator.AND, Operator.OR, Operator.XOR),
                                Arbitraries.lazy(RuleParserProperties::expression),
                                Arbitraries.lazy(RuleParserProperties::expression))
                        .as(Binary::new)));
    }

    /** Lower-case names, and names that start with a keyword (ANDROID, NOTE) but aren't one. */
    private static Arbitrary<String> names() {
        Arbitrary<String> lower = Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(6);
        Arbitrary<String> keywordPrefixed = Combinators.combine(
                        Arbitraries.of(KEYWORDS),
                        Arbitraries.strings().withCharRange('A', 'Z').withCharRange('a', 'z').withCharRange('0', '9')
                                .withChars('_').ofMinLength(1).ofMaxLength(4))
                .as(String::concat)
                .filter(name -> !KEYWORDS.contains(name));
        return Arbitraries.oneOf(lower, keywordPrefixed);
    }

    private static Arbitrary<Expr> comparisons() {
        Arbitrary<RuleTerm> numbers = Arbitraries.integers().between(0, 3).flatMap(scale -> Arbitraries.bigDecimals()
                        .between(new BigDecimal("-1000000"), new BigDecimal("1000000")).ofScale(scale))
                .map(NumberLiteral::new);
        Arbitrary<RuleTerm> dates = Combinators.combine(
                        Arbitraries.longs().between(0, 4_102_444_800L), Arbitraries.integers().between(0, 999_999_999))
                .as((seconds, nanos) -> new DateLiteral(Instant.ofEpochSecond(seconds, nanos)));
        Arbitrary<RuleTerm> operands = Arbitraries.oneOf(names().map(VariableName::new), numbers, dates);
        return Combinators.combine(
                        Arbitraries.of(SYMBOLS.keySet()), operands, operands, Arbitraries.integers().between(0, 2))
                .as(Compare::new)
                .filter(compare -> !(compare.lhs() instanceof Literal && compare.rhs() instanceof Literal
                        && compare.lhs().getClass() != compare.rhs().getClass()))
                .map(Expr.class::cast);
    }

    /** The tree in post order, as {@link Rule.Builder} would be called. */
    private static List<RuleTerm> postfix(Expr expr) {
        List<RuleTerm> terms = new ArrayList<>();
        walk(expr, terms);
        return terms;
    }

    private static void walk(Expr expr, List<RuleTerm> terms) {
        switch (expr) {
            case Prop(String name) -> terms.add(new PropositionName(name));
            case Compare(Operator quantifier, RuleTerm lhs, RuleTerm rhs, int ignored) -> {
                terms.add(lhs);
                terms.add(rhs);
                terms.add(quantifier);
            }
            case Not(Expr operand) -> {
                walk(operand, terms);
                terms.add(Operator.NOT);
            }
            case Binary(Operator operator, Expr lhs, Expr rhs) -> {
                walk(lhs, terms);
                walk(rhs, terms);
                terms.add(operator);
            }
        }
    }

    /** Binding strength: OR loosest, then XOR, AND, NOT; names and comparisons are atoms. */
    private static int precedence(Expr expr) {
        return switch (expr) {
            case Binary(Operator operator, Expr ignored, Expr ignored2) -> switch (operator) {
                case OR -> 1;
                case XOR -> 2;
                default -> 3;
            };
            case Not ignored -> 4;
            case Prop ignored -> 5;
            case Compare ignored -> 5;
        };
    }

    /**
     * Prints a tree to infix with random whitespace: at least one space where two words meet, and sometimes none
     * around symbols and parentheses.
     */
    private record Printer(Random random) {

        private String gap() {
            return random.nextBoolean() ? "" : space();
        }

        private String space() {
            return SPACES.get(random.nextInt(SPACES.size()));
        }

        /** Infix with only the parentheses precedence and left associativity need. */
        String minimal(Expr expr) {
            return switch (expr) {
                case Prop(String name) -> name;
                case Compare compare -> comparison(compare);
                case Not(Expr operand) -> precedence(operand) < 4
                        ? "NOT" + gap() + "(" + gap() + minimal(operand) + gap() + ")"
                        : "NOT" + space() + minimal(operand);
                case Binary(Operator operator, Expr lhs, Expr rhs) -> wrap(lhs, precedence(lhs) < precedence(expr))
                        + operator.name() + wrap(rhs, precedence(rhs) <= precedence(expr));
            };
        }

        /** An operand of a binary operator, with the whitespace on its operator's side included. */
        private String wrap(Expr expr, boolean parenthesise) {
            return parenthesise ? gap() + "(" + gap() + minimal(expr) + gap() + ")" + gap()
                    : space() + minimal(expr) + space();
        }

        /** Infix with every compound expression in parentheses. */
        String full(Expr expr) {
            return switch (expr) {
                case Prop(String name) -> name;
                case Compare compare -> "(" + gap() + comparison(compare) + gap() + ")";
                case Not(Expr operand) -> "(" + gap() + "NOT" + space() + full(operand) + gap() + ")";
                case Binary(Operator operator, Expr lhs, Expr rhs) -> "(" + gap() + full(lhs) + space()
                        + operator.name() + space() + full(rhs) + gap() + ")";
            };
        }

        private String comparison(Compare compare) {
            Operator quantifier = compare.quantifier();
            return switch (compare.spelling()) {
                case 0 -> operand(compare.lhs()) + gap() + SYMBOLS.get(quantifier) + gap() + operand(compare.rhs());
                case 1 -> operand(compare.lhs()) + space() + quantifier.bookName() + space() + operand(compare.rhs());
                default -> operand(compare.lhs()) + space() + quantifier.name() + space() + operand(compare.rhs());
            };
        }
    }

    private static String operand(RuleTerm term) {
        return switch (term) {
            case VariableName(String name) -> name;
            case NumberLiteral(BigDecimal value) -> value.toPlainString();
            case DateLiteral(Instant value) -> "@" + value;
            default -> throw new AssertionError(term);
        };
    }
}
