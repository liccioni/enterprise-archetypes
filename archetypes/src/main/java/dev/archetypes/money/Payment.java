package dev.archetypes.money;

import java.time.Instant;
import java.util.Objects;

/**
 * An amount of money passed from one party to another (§11.9, Table 11.7).
 *
 * <p>The book draws Payment as a kind of Money; records can't extend one another and a payment has an amount, so it
 * holds one. Payer and payee aren't fields: the book draws no link to parties, and whatever records the payment
 * (such as an order) knows who they are.
 *
 * @param amount how much was paid; its sign isn't checked here, whatever records the payment decides (an order
 *     requires it to be positive)
 * @param dateMade when the payer made it; nullable
 * @param dateReceived when the payee received it; nullable
 * @param dateDue when it was due; nullable
 * @param dateCleared when it cleared; nullable, and not before {@code dateMade}
 * @param method how it was paid; nullable
 */
public record Payment(
        Money amount,
        Instant dateMade,
        Instant dateReceived,
        Instant dateDue,
        Instant dateCleared,
        PaymentMethod method) {

    public Payment {
        Objects.requireNonNull(amount, "amount");
        if (dateMade != null && dateCleared != null && dateCleared.isBefore(dateMade)) {
            throw new IllegalArgumentException("dateCleared must not be before dateMade");
        }
    }

    /** A payment of {@code amount} with no dates or method recorded. */
    public Payment(Money amount) {
        this(amount, null, null, null, null, null);
    }
}
