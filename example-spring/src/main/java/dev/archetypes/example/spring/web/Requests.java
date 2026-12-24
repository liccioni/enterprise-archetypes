package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.NoSuchElementException;

/** Checks shared by the request records: what a client got wrong is an {@link IllegalArgumentException}, a 400. */
final class Requests {

    private Requests() {}

    static <T> T required(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    /** A thread topic goes in URL paths, where these characters would break the thread. */
    static String topic(String topicName) {
        if (topicName != null && (topicName.contains("/") || topicName.contains(";") || topicName.contains("\\"))) {
            throw new IllegalArgumentException("A topic can't contain / ; or \\: " + topicName);
        }
        return topicName;
    }

    /** The registered currency with that code; a code the app doesn't know is the client's mistake. */
    static Currency currency(CurrencyRegistry currencies, String code) {
        try {
            return currencies.currency(required(code, "currency"));
        } catch (NoSuchElementException e) {
            throw new IllegalArgumentException("no currency " + code, e);
        }
    }

    /** A one-rule set named as the rule, read from its infix condition (§12.16); null when {@code rule} is. */
    static RuleSet ruleSet(NewProduct.NewRule rule, String field) {
        if (rule == null) {
            return null;
        }
        String name = required(rule.name(), field + ".name");
        return RuleSet.of(name, RuleParser.parse(name, required(rule.condition(), field + ".condition")));
    }
}
