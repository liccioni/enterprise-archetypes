package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.util.NoSuchElementException;

/** Checks shared by the request records: what a client got wrong is an {@link IllegalArgumentException}, a 400. */
public final class Requests {

    private Requests() {}

    public static <T> T required(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    /** A thread topic goes in URL paths, where these characters would break the thread. */
    public static String topic(String topicName) {
        if (topicName != null && (topicName.contains("/") || topicName.contains(";") || topicName.contains("\\"))) {
            throw new IllegalArgumentException("A topic can't contain / ; or \\: " + topicName);
        }
        return topicName;
    }

    /** The most digits, and the largest scale either way, a number from a request may have (Phase 18b). */
    public static final int MAX_DIGITS = 38;

    /**
     * {@code value}, if it is small enough to work with: a number like {@code 1E+999999999} would take the server's
     * memory to write out or round, so it is the client's mistake.
     */
    public static BigDecimal decimal(BigDecimal value, String field) {
        if (value != null && (value.precision() > MAX_DIGITS || Math.abs(value.scale()) > MAX_DIGITS)) {
            throw new IllegalArgumentException(field + " has more than " + MAX_DIGITS
                    + " digits, or more than that many places either side of the point");
        }
        return value;
    }

    /** The registered currency with that code; a code the app doesn't know is the client's mistake. */
    public static Currency currency(CurrencyRegistry currencies, String code) {
        try {
            return currencies.currency(required(code, "currency"));
        } catch (NoSuchElementException e) {
            throw new IllegalArgumentException("no currency " + code, e);
        }
    }

    /** A one-rule set named as the rule, read from its infix condition (§12.16); null when {@code rule} is. */
    static RuleSet ruleSet(NewRuleText rule, String field) {
        if (rule == null) {
            return null;
        }
        String name = required(rule.name(), field + ".name");
        return RuleSet.of(name, RuleParser.parse(name, required(rule.condition(), field + ".condition")));
    }
}
