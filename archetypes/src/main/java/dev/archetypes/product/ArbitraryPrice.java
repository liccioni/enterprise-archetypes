package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartySignature;
import java.util.List;
import java.util.Objects;

/**
 * A one-off price for a single instance, such as a discount on a shop-soiled item, and who approved it (§7.22.1).
 *
 * <p>It doesn't extend {@link Price}: validity and preconditions mean nothing for a one-off.
 *
 * @param amount what the instance was sold for
 * @param reason why; nullable
 * @param approvedBy who approved it; null means nobody
 */
public record ArbitraryPrice(Money amount, String reason, List<PartySignature> approvedBy) implements SalePrice {

    public ArbitraryPrice {
        Objects.requireNonNull(amount, "amount");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        approvedBy = approvedBy == null ? List.of() : List.copyOf(approvedBy);
    }
}
