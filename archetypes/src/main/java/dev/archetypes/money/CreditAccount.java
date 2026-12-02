package dev.archetypes.money;

import java.util.Objects;

/**
 * The limits on a credit card (§11.9.3).
 *
 * @param creditLimit the most that may be owed; not negative
 * @param dailyWithdrawalLimit the most that may be drawn in cash in a day; not negative, in the same currency
 */
public record CreditAccount(Money creditLimit, Money dailyWithdrawalLimit) implements CardAccount {

    public CreditAccount {
        Objects.requireNonNull(creditLimit, "creditLimit");
        Objects.requireNonNull(dailyWithdrawalLimit, "dailyWithdrawalLimit");
        if (!creditLimit.currency().equals(dailyWithdrawalLimit.currency())) {
            throw new IllegalArgumentException("a card's limits must be in one currency");
        }
        if (creditLimit.amount().signum() < 0 || dailyWithdrawalLimit.amount().signum() < 0) {
            throw new IllegalArgumentException("a card's limits must not be negative");
        }
    }
}
