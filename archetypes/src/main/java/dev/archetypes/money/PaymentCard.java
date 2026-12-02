package dev.archetypes.money;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.Objects;

/**
 * Payment by a credit, debit or other card (§11.9.3, Table 11.9).
 *
 * <p>The book's card verification code is left out on purpose: card-industry rules forbid storing it once a
 * payment is authorized, and a field for it would invite storing it. The book's credit and debit card subtypes
 * become the nullable {@link CardAccount}.
 *
 * @param cardAssociationName e.g. {@code Visa}
 * @param cardNumber the number on the card
 * @param nameOnCard the holder's name as printed
 * @param expiryDate when the card expires
 * @param billingAddress the holder's billing address, as a single line
 * @param validFrom when the card became valid; nullable, and not after {@code expiryDate}
 * @param issueNumber nullable
 * @param account credit or debit details; nullable for other kinds of card
 */
public record PaymentCard(
        String cardAssociationName,
        String cardNumber,
        String nameOnCard,
        Instant expiryDate,
        String billingAddress,
        Instant validFrom,
        String issueNumber,
        CardAccount account)
        implements PaymentMethod {

    public PaymentCard {
        Preconditions.requireNonBlank(cardAssociationName, "cardAssociationName");
        Preconditions.requireNonBlank(cardNumber, "cardNumber");
        Preconditions.requireNonBlank(nameOnCard, "nameOnCard");
        Objects.requireNonNull(expiryDate, "expiryDate");
        Preconditions.requireNonBlank(billingAddress, "billingAddress");
        Preconditions.requireNullOrNonBlank(issueNumber, "issueNumber");
        if (validFrom != null && validFrom.isAfter(expiryDate)) {
            throw new IllegalArgumentException("validFrom must not be after expiryDate");
        }
    }
}
