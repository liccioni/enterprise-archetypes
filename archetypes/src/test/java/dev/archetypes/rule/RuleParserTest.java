package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleParserTest {

    private static PropositionName p(String name) {
        return new PropositionName(name);
    }

    private static VariableName v(String name) {
        return new VariableName(name);
    }

    private static List<RuleTerm> terms(String infix) {
        return RuleParser.parse("r", infix).terms();
    }

    @Test
    @DisplayName("§12.16 a single proposition")
    void singleProposition() {
        Rule rule = RuleParser.parse("isGold", "passengerIsGoldCardHolder");

        assertThat(rule).isEqualTo(Rule.builder("isGold").proposition("passengerIsGoldCardHolder").build());
    }

    @Test
    @DisplayName("§12.16 a comparison with a number literal keeps its scale")
    void numberLiteral() {
        assertThat(terms("x >= 10")).containsExactly(v("x"), new NumberLiteral(BigDecimal.TEN),
                Operator.GREATER_THAN_OR_EQUAL_TO);
        assertThat(terms("x >= 10.00")).containsExactly(v("x"), new NumberLiteral(new BigDecimal("10.00")),
                Operator.GREATER_THAN_OR_EQUAL_TO);
        assertThat(terms("-2.5 < x")).containsExactly(new NumberLiteral(new BigDecimal("-2.5")), v("x"),
                Operator.LESS_THAN);
    }

    @Test
    @DisplayName("§12.16 a comparison with a date literal")
    void dateLiteral() {
        assertThat(terms("due < @2026-12-04T09:00:00Z")).containsExactly(v("due"),
                new DateLiteral(Instant.parse("2026-12-04T09:00:00Z")), Operator.LESS_THAN);
        assertThat(terms("(@2026-12-04T09:00:00.5+01:00 = due)")).containsExactly(
                new DateLiteral(Instant.parse("2026-12-04T08:00:00.5Z")), v("due"), Operator.EQUAL_TO);
    }

    @Test
    @DisplayName("§12.12 each quantifier in its symbol, book and enum spelling")
    void quantifierSpellings() {
        List<List<String>> spellings = List.of(
                List.of("=", "EQUALTO", "EQUAL_TO"),
                List.of("!=", "NOTEQUALTO", "NOT_EQUAL_TO"),
                List.of(">", "GREATERTHAN", "GREATER_THAN"),
                List.of("<", "LESSTHAN", "LESS_THAN"),
                List.of(">=", "GREATERTHANOREQUALTO", "GREATER_THAN_OR_EQUAL_TO"),
                List.of("<=", "LESSTHANOREQUALTO", "LESS_THAN_OR_EQUAL_TO"));
        for (List<String> forms : spellings) {
            Operator expected = Operator.valueOf(forms.get(2));
            for (String form : forms) {
                assertThat(terms("x " + form + " y")).as(form).containsExactly(v("x"), v("y"), expected);
            }
            assertThat(terms("x" + forms.get(0) + "y")).containsExactly(v("x"), v("y"), expected);
        }
    }

    @Test
    @DisplayName("§12.16 null arguments")
    void nulls() {
        assertThatThrownBy(() -> RuleParser.parse(null, "a"))
                .isInstanceOf(NullPointerException.class).hasMessage("name");
        assertThatThrownBy(() -> RuleParser.parse("r", null))
                .isInstanceOf(NullPointerException.class).hasMessage("infix");
    }

    @Test
    @DisplayName("§12.16 AND binds tighter than XOR, XOR tighter than OR")
    void precedence() {
        assertThat(terms("a OR b AND c")).containsExactly(p("a"), p("b"), p("c"), Operator.AND, Operator.OR);
        assertThat(terms("a AND b OR c")).containsExactly(p("a"), p("b"), Operator.AND, p("c"), Operator.OR);
        assertThat(terms("a XOR b OR c")).containsExactly(p("a"), p("b"), Operator.XOR, p("c"), Operator.OR);
        assertThat(terms("a OR b XOR c")).containsExactly(p("a"), p("b"), p("c"), Operator.XOR, Operator.OR);
        assertThat(terms("a XOR b AND c")).containsExactly(p("a"), p("b"), p("c"), Operator.AND, Operator.XOR);
    }

    @Test
    @DisplayName("§12.16 AND, XOR and OR are left-associative")
    void leftAssociative() {
        assertThat(terms("a AND b AND c")).containsExactly(p("a"), p("b"), Operator.AND, p("c"), Operator.AND);
        assertThat(terms("a OR b OR c")).containsExactly(p("a"), p("b"), Operator.OR, p("c"), Operator.OR);
        assertThat(terms("a XOR b XOR c")).containsExactly(p("a"), p("b"), Operator.XOR, p("c"), Operator.XOR);
    }

    @Test
    @DisplayName("§12.16 NOT binds tighter than AND, and below a comparison")
    void not() {
        assertThat(terms("NOT a AND b")).containsExactly(p("a"), Operator.NOT, p("b"), Operator.AND);
        assertThat(terms("NOT NOT a")).containsExactly(p("a"), Operator.NOT, Operator.NOT);
        assertThat(terms("NOT x < 3")).containsExactly(v("x"), new NumberLiteral(new BigDecimal("3")),
                Operator.LESS_THAN, Operator.NOT);
        assertThat(terms("NOT (a AND b)")).containsExactly(p("a"), p("b"), Operator.AND, Operator.NOT);
    }

    @Test
    @DisplayName("§12.16 parentheses override precedence")
    void parentheses() {
        assertThat(terms("(a OR b) AND c")).containsExactly(p("a"), p("b"), Operator.OR, p("c"), Operator.AND);
        assertThat(terms("a AND (b AND c)")).containsExactly(p("a"), p("b"), p("c"), Operator.AND, Operator.AND);
        assertThat(terms("((a))")).containsExactly(p("a"));
        assertThat(terms("(x <= y)")).containsExactly(v("x"), v("y"), Operator.LESS_THAN_OR_EQUAL_TO);
    }

    @Test
    @DisplayName("§12.16 the upgrade rule in infix gives the book's RPN")
    void upgradeRule() {
        Rule rule = RuleParser.parse("suitableForUpgrade", """
                passengerIsEconomy AND ( passengerIsGoldCardHolder OR passengerIsSilverCardHolder )
                AND ( passengerCarryOnBaggageWeightKg LESSTHANOREQUALTO carryOnBaggageAllowanceKg )
                AND passengerDressIsSmart""");

        assertThat(rule).isEqualTo(RuleTest.UPGRADE);
    }

    @Test
    @DisplayName("§12.16 a name is a variable next to a quantifier and a proposition elsewhere")
    void variableOrProposition() {
        assertThat(terms("x AND x = y AND 1 < x")).containsExactly(p("x"), v("x"), v("y"), Operator.EQUAL_TO,
                Operator.AND, new NumberLiteral(BigDecimal.ONE), v("x"), Operator.LESS_THAN, Operator.AND);
    }

    @Test
    @DisplayName("§12.17 a parsed rule evaluates like a built one")
    void evaluates() {
        Rule rule = RuleParser.parse("volume", "quantityOrdered >= 10 AND NOT blocked");
        RuleContext context = RuleContext.named("c")
                .withVariable("quantityOrdered", new BigDecimal("10.00"))
                .withProposition("blocked", false);

        assertThat(rule.evaluate(context)).isEqualTo(new Proposition("volume", true));
    }

    @Test
    @DisplayName("§12.16 whitespace is free")
    void whitespace() {
        assertThat(terms("\t(a\nAND   b)OR(c)  ")).containsExactly(p("a"), p("b"), Operator.AND, p("c"), Operator.OR);
    }

    @Test
    @DisplayName("§12.16 keywords are upper case; lower case is a name")
    void caseSensitive() {
        assertThat(terms("and")).containsExactly(p("and"));
    }

    @Test
    @DisplayName("§12.16 a syntax error names its column")
    void syntaxErrors() {
        assertError("", 1, "§12.16 expected a name, literal, NOT or \"(\" at column 1 but found end of input");
        assertError("   ", 4, "§12.16 expected a name, literal, NOT or \"(\" at column 4 but found end of input");
        assertError("a # b", 3, "§12.16 unexpected character U+0023 \"#\" at column 3");
        assertError("x ! y", 4, "§12.16 expected \"=\" after \"!\" at column 4");
        assertError("x !", 4, "§12.16 expected \"=\" after \"!\" at column 4");
        assertError("x < -", 6, "§12.16 expected a digit at column 6 but found end of input");
        assertError("x < -a", 6, "§12.16 expected a digit at column 6 but found \"a\"");
        assertError("x < 1. AND a", 7, "§12.16 expected a digit at column 7 but found \" \"");
        assertError("x < @2026-13-01T00:00:00Z", 5,
                "§12.16 expected an ISO-8601 instant after \"@\" at column 5 but found \"@2026-13-01T00:00:00Z\"");
        assertError("x < @", 5, "§12.16 expected an ISO-8601 instant after \"@\" at column 5 but found \"@\"");
        assertError("(a AND b", 9, "§12.16 expected \")\" at column 9 but found end of input");
        assertError("a AND b)", 8, "§12.16 expected end of input at column 8 but found \")\"");
        assertError("a b", 3, "§12.16 expected end of input at column 3 but found \"b\"");
        assertError("a AND", 6, "§12.16 expected a name, literal, NOT or \"(\" at column 6 but found end of input");
        assertError("AND a", 1, "§12.16 expected a name, literal, NOT or \"(\" at column 1 but found \"AND\"");
        assertError("()", 2, "§12.16 expected a name, literal, NOT or \"(\" at column 2 but found \")\"");
        assertError("x <", 4, "§12.16 expected a name or literal at column 4 but found end of input");
        assertError("x < (y)", 5, "§12.16 expected a name or literal at column 5 but found \"(\"");
        assertError("10", 1, "§12.16 a literal must be compared, at column 1");
        assertError("10 AND a", 1, "§12.16 a literal must be compared, at column 1");
        assertError("a AND @2026-01-01T00:00:00Z", 7, "§12.16 a literal must be compared, at column 7");
        assertError("x < y < z", 7, "§12.16 a proposition can't be compared, at column 7");
        assertError("(x) < 3", 5, "§12.16 a proposition can't be compared, at column 5");
        assertError("NOT (a) = b", 9, "§12.16 a proposition can't be compared, at column 9");
        assertError("10 < @2026-01-01T00:00:00Z", 4, "§12.16 can't compare a number with a date at column 4");
        assertError("@2026-01-01T00:00:00Z = 1", 23, "§12.16 can't compare a date with a number at column 23");
    }

    @Test
    @DisplayName("§12.16 a syntax error is an IllegalArgumentException; a blank rule name is Rule's own")
    void errorTypes() {
        assertThatThrownBy(() -> terms(")")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RuleParser.parse(" ", "a"))
                .isInstanceOf(IllegalArgumentException.class)
                .isNotInstanceOf(RuleSyntaxException.class);
    }

    @Test
    @DisplayName("§12.16 literals compared with each other are allowed")
    void literalsCompared() {
        assertThat(terms("1 < 2")).containsExactly(new NumberLiteral(BigDecimal.ONE),
                new NumberLiteral(new BigDecimal("2")), Operator.LESS_THAN);
    }

    @Test
    @DisplayName("§12.16 parentheses nest at most 256 deep; deeper is a syntax error, not a stack overflow")
    void nestingDepth() {
        assertThat(terms("(".repeat(256) + "a" + ")".repeat(256))).containsExactly(p("a"));
        assertError("(".repeat(5000) + "a" + ")".repeat(5000), 257,
                "§12.16 parentheses nest deeper than 256 at column 257");
        assertError("NOT (".repeat(300) + "a" + ")".repeat(300), 257 * 5,
                "§12.16 parentheses nest deeper than 256 at column 1285");
    }

    @Test
    @DisplayName("§12.16 any number of NOTs, without a stack overflow")
    void manyNots() {
        List<RuleTerm> terms = terms("NOT ".repeat(90_000) + "a");

        assertThat(terms).hasSize(90_001).startsWith(p("a")).endsWith(Operator.NOT);
    }

    @Test
    @DisplayName("§12.16 an identifier-ignorable character is refused, not hidden in a name")
    void ignorableCharacters() {
        assertError("a AND\u200B b", 6, "§12.16 unexpected character U+200B at column 6");
        assertError("a\u0000", 2, "§12.16 unexpected character U+0000 at column 2");
    }

    private static void assertError(String infix, int column, String message) {
        assertThatThrownBy(() -> terms(infix))
                .as(infix)
                .isInstanceOfSatisfying(RuleSyntaxException.class, e -> assertThat(e.column()).isEqualTo(column))
                .hasMessage(message);
    }
}
