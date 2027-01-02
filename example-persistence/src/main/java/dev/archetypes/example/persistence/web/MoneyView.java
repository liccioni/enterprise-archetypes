package dev.archetypes.example.persistence.web;

import dev.archetypes.money.Money;
import java.math.BigDecimal;

/**
 * An amount of money in a response: the amount as a string, so no client reads it as a binary float, and the
 * currency's alphabetic code. Amounts are unrounded and written without trailing zeros, since what the database
 * returns has lost them ({@code Amounts}) and what the library computes has whatever scale its arithmetic gave;
 * rounding for display is the client's policy.
 */
public record MoneyView(String amount, String currency) {

    public static MoneyView of(Money money) {
        BigDecimal stripped = money.amount().stripTrailingZeros();
        return new MoneyView((stripped.scale() < 0 ? stripped.setScale(0) : stripped).toPlainString(),
                money.currency().alphabeticCode());
    }
}
