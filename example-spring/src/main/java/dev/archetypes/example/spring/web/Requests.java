package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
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

    /** The registered currency with that code; a code the app doesn't know is the client's mistake. */
    static Currency currency(CurrencyRegistry currencies, String code) {
        try {
            return currencies.currency(required(code, "currency"));
        } catch (NoSuchElementException e) {
            throw new IllegalArgumentException("no currency " + code, e);
        }
    }
}
