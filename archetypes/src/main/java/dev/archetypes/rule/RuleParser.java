package dev.archetypes.rule;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reads a rule written in infix, with parentheses and precedence, into the Reverse Polish Notation a {@link Rule}
 * holds: the preprocessor §12.16 suggests for people who prefer infix.
 *
 * <p>Grammar, lowest precedence first: {@code or := xor {OR xor}}, {@code xor := and {XOR and}},
 * {@code and := unary {AND unary}}, {@code unary := NOT unary | primary},
 * {@code primary := "(" or ")" | operand QUANTIFIER operand | name}, {@code operand := name | number | date}.
 * AND, XOR and OR are left-associative; comparisons don't chain. Parentheses nest at most 256 deep; NOTs may
 * repeat any number of times.
 *
 * <p>A name next to a quantifier is a variable, any other name a proposition. A quantifier is spelled as a symbol
 * ({@code = != > < >= <=}), as the book's word ({@code LESSTHANOREQUALTO}) or as the {@link Operator} name
 * ({@code LESS_THAN_OR_EQUAL_TO}). Keywords are upper case and reserved. A name is a Java identifier read
 * {@code char} by {@code char}, so only Basic Multilingual Plane letters work (no supplementary code points), and
 * identifier-ignorable characters such as U+200B are refused rather than hidden inside a name. A number is {@code -?digits[.digits]},
 * scale kept; a date is {@code @} and an ISO-8601 instant, e.g. {@code @2026-12-04T09:00:00Z}.
 */
public final class RuleParser {

    private enum Kind { NAME, NUMBER, DATE, OPERATOR, OPEN, CLOSE, END }

    /** A token; {@code term} is the operator or literal it stands for, null for names and punctuation. */
    private record Token(Kind kind, String text, int column, RuleTerm term) {

        boolean is(Operator operator) {
            return kind == Kind.OPERATOR && term == operator;
        }

        boolean isQuantifier() {
            return kind == Kind.OPERATOR && ((Operator) term).isQuantifier();
        }

        boolean isOperand() {
            return kind == Kind.NAME || kind == Kind.NUMBER || kind == Kind.DATE;
        }

        String describe() {
            return kind == Kind.END ? "end of input" : "\"" + text + "\"";
        }
    }

    private static final Map<String, Operator> KEYWORDS = keywords();

    /** How deep parentheses may nest, so deep input is a syntax error rather than a stack overflow. */
    private static final int MAX_DEPTH = 256;

    /** The binary Boolean operators, loosest first. */
    private static final List<Operator> BINARY = List.of(Operator.OR, Operator.XOR, Operator.AND);

    private final List<Token> tokens;
    private final List<RuleTerm> terms = new ArrayList<>();
    private int next;
    private int depth;

    private RuleParser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /**
     * Parses {@code infix} into a rule called {@code name}.
     *
     * @throws RuleSyntaxException if the text isn't a well-formed rule; the message starts with "§12.16" and gives
     *     the column
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public static Rule parse(String name, String infix) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(infix, "infix");
        RuleParser parser = new RuleParser(tokenize(infix));
        parser.binary(0);
        parser.expect(Kind.END, "end of input");
        return new Rule(name, parser.terms);
    }

    /** Parses one level of {@link #BINARY} and everything tighter, left-associatively. */
    private void binary(int level) {
        if (level == BINARY.size()) {
            unary();
            return;
        }
        Operator operator = BINARY.get(level);
        binary(level + 1);
        while (peek().is(operator)) {
            next++;
            binary(level + 1);
            terms.add(operator);
        }
    }

    /** A loop, not recursion, so any number of NOTs fits on the stack. */
    private void unary() {
        int nots = 0;
        while (peek().is(Operator.NOT)) {
            next++;
            nots++;
        }
        primary();
        Token after = peek();
        if (after.isQuantifier()) {
            throw new RuleSyntaxException(
                    "§12.16 a proposition can't be compared, at column " + after.column(), after.column());
        }
        for (int n = 0; n < nots; n++) {
            terms.add(Operator.NOT);
        }
    }

    private void primary() {
        Token first = peek();
        if (first.kind() == Kind.OPEN) {
            if (++depth > MAX_DEPTH) {
                throw new RuleSyntaxException("§12.16 parentheses nest deeper than " + MAX_DEPTH + " at column "
                        + first.column(), first.column());
            }
            next++;
            binary(0);
            expect(Kind.CLOSE, "\")\"");
            depth--;
            return;
        }
        if (!first.isOperand()) {
            throw expected("a name, literal, NOT or \"(\"", first);
        }
        next++;
        if (peek().isQuantifier()) {
            Token quantifier = tokens.get(next++);
            Token second = peek();
            if (!second.isOperand()) {
                throw expected("a name or literal", second);
            }
            next++;
            if (first.term() != null && second.term() != null
                    && first.term().getClass() != second.term().getClass()) {
                throw new RuleSyntaxException("§12.16 can't compare a " + first.kind().name().toLowerCase()
                        + " with a " + second.kind().name().toLowerCase() + " at column " + quantifier.column(),
                        quantifier.column());
            }
            terms.add(variable(first));
            terms.add(variable(second));
            terms.add(quantifier.term());
        } else if (first.kind() == Kind.NAME) {
            terms.add(new PropositionName(first.text()));
        } else {
            throw new RuleSyntaxException(
                    "§12.16 a literal must be compared, at column " + first.column(), first.column());
        }
    }

    private static RuleTerm variable(Token operand) {
        return operand.kind() == Kind.NAME ? new VariableName(operand.text()) : operand.term();
    }

    private Token peek() {
        return tokens.get(next);
    }

    private void expect(Kind kind, String what) {
        Token token = peek();
        if (token.kind() != kind) {
            throw expected(what, token);
        }
        next++;
    }

    private static RuleSyntaxException expected(String what, Token found) {
        return new RuleSyntaxException("§12.16 expected " + what + " at column " + found.column() + " but found "
                + found.describe(), found.column());
    }

    private static List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            int column = i + 1;
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '(' || c == ')') {
                tokens.add(new Token(c == '(' ? Kind.OPEN : Kind.CLOSE, String.valueOf(c), column, null));
                i++;
            } else if (c == '=' || c == '!' || c == '<' || c == '>') {
                boolean withEquals = i + 1 < text.length() && text.charAt(i + 1) == '=';
                if (c == '!' && !withEquals) {
                    throw new RuleSyntaxException(
                            "§12.16 expected \"=\" after \"!\" at column " + (column + 1), column + 1);
                }
                int end = c != '=' && withEquals ? i + 2 : i + 1;
                String symbol = text.substring(i, end);
                tokens.add(new Token(Kind.OPERATOR, symbol, column, KEYWORDS.get(symbol)));
                i = end;
            } else if (c == '-' || isDigit(c)) {
                int end = digits(text, c == '-' ? i + 1 : i);
                if (end < text.length() && text.charAt(end) == '.') {
                    end = digits(text, end + 1);
                }
                String number = text.substring(i, end);
                tokens.add(new Token(Kind.NUMBER, number, column, new NumberLiteral(new BigDecimal(number))));
                i = end;
            } else if (c == '@') {
                int end = i + 1;
                while (end < text.length() && isInstantChar(text.charAt(end))) {
                    end++;
                }
                String date = text.substring(i, end);
                try {
                    tokens.add(new Token(Kind.DATE, date, column, new DateLiteral(Instant.parse(date.substring(1)))));
                } catch (DateTimeParseException e) {
                    throw new RuleSyntaxException("§12.16 expected an ISO-8601 instant after \"@\" at column "
                            + column + " but found \"" + date + "\"", column);
                }
                i = end;
            } else if (Character.isJavaIdentifierStart(c)) {
                int end = i + 1;
                while (end < text.length() && Character.isJavaIdentifierPart(text.charAt(end))
                        && !Character.isIdentifierIgnorable(text.charAt(end))) {
                    end++;
                }
                String word = text.substring(i, end);
                Operator keyword = KEYWORDS.get(word);
                tokens.add(new Token(keyword == null ? Kind.NAME : Kind.OPERATOR, word, column, keyword));
                i = end;
            } else {
                String shown = String.format("U+%04X", (int) c)
                        + (Character.isIdentifierIgnorable(c) ? "" : " \"" + c + "\"");
                throw new RuleSyntaxException("§12.16 unexpected character " + shown + " at column " + column, column);
            }
        }
        tokens.add(new Token(Kind.END, "", text.length() + 1, null));
        return tokens;
    }

    /** The end of the run of digits starting at {@code start}, which must hold at least one. */
    private static int digits(String text, int start) {
        int end = start;
        while (end < text.length() && isDigit(text.charAt(end))) {
            end++;
        }
        if (end == start) {
            String found = end < text.length() ? "\"" + text.charAt(end) + "\"" : "end of input";
            throw new RuleSyntaxException(
                    "§12.16 expected a digit at column " + (start + 1) + " but found " + found, start + 1);
        }
        return end;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isInstantChar(char c) {
        return Character.isLetterOrDigit(c) || "-:.+".indexOf(c) >= 0;
    }

    private static Map<String, Operator> keywords() {
        Map<String, Operator> keywords = new HashMap<>();
        for (Operator operator : Operator.values()) {
            keywords.put(operator.name(), operator);
            keywords.put(operator.bookName(), operator);
        }
        keywords.put("=", Operator.EQUAL_TO);
        keywords.put("!=", Operator.NOT_EQUAL_TO);
        keywords.put(">", Operator.GREATER_THAN);
        keywords.put("<", Operator.LESS_THAN);
        keywords.put(">=", Operator.GREATER_THAN_OR_EQUAL_TO);
        keywords.put("<=", Operator.LESS_THAN_OR_EQUAL_TO);
        return Map.copyOf(keywords);
    }
}
