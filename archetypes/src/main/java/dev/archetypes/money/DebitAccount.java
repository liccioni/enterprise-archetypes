package dev.archetypes.money;

import java.util.Objects;

/**
 * The limit on a debit card (§11.9.3).
 *
 * @param dailyWithdrawalLimit the most that may be drawn in cash in a day; not negative
 */
public record DebitAccount(Money dailyWithdrawalLimit) implements CardAccount {

    public DebitAccount {
        Objects.requireNonNull(dailyWithdrawalLimit, "dailyWithdrawalLimit");
        if (dailyWithdrawalLimit.amount().signum() < 0) {
            throw new IllegalArgumentException("a card's limits must not be negative");
        }
    }
}
