package dev.archetypes.product;

import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A set of instances of one product type that are tracked together, usually for quality control or a recall
 * (§7.9, Table 7.4), e.g. a day's run of yoghurt or a print run of wallpaper.
 *
 * <p>A batch has identity: unlike a plain record, {@code equals} ignores every field but the batch identifier. No
 * order is enforced between its dates, since the book doesn't relate them. Sell-by and use-by are instants and
 * count inclusively, so store the last moment allowed (e.g. the end of the day), not the start of the day.
 *
 * @param batchIdentifier what the batch is called
 * @param batchOf the product type its instances are
 * @param numberInBatch how many instances it holds; at least 1
 * @param dateProduced when it was produced, or finished if produced over time; nullable
 * @param sellBy the last moment its instances may be sold; nullable
 * @param useBy the last moment its instances may be used; nullable
 * @param bestBefore when its instances pass their best quality; nullable
 * @param startSerialNumber the first instance's serial number; nullable, but only with {@code endSerialNumber}
 * @param endSerialNumber the last instance's serial number; the book assumes the numbers between are consecutive
 * @param comments notes about the batch; nullable
 * @param checkedBy the signatures of those who checked it; null means none
 */
public record Batch(
        BatchIdentifier batchIdentifier,
        ProductIdentifier batchOf,
        int numberInBatch,
        Instant dateProduced,
        Instant sellBy,
        Instant useBy,
        Instant bestBefore,
        SerialNumber startSerialNumber,
        SerialNumber endSerialNumber,
        String comments,
        List<PartySignature> checkedBy) {

    public Batch {
        Objects.requireNonNull(batchIdentifier, "batchIdentifier");
        Objects.requireNonNull(batchOf, "batchOf");
        if (numberInBatch < 1) {
            throw new IllegalArgumentException("§7.9 a batch holds at least one instance, not " + numberInBatch);
        }
        if ((startSerialNumber == null) != (endSerialNumber == null)) {
            throw new IllegalArgumentException("§7.9 a serial-number range needs both its first and last numbers");
        }
        checkedBy = checkedBy == null ? List.of() : List.copyOf(checkedBy);
    }

    /** A batch with only what Table 7.4 requires. */
    public static Batch of(BatchIdentifier batchIdentifier, ProductIdentifier batchOf, int numberInBatch) {
        return new Batch(batchIdentifier, batchOf, numberInBatch, null, null, null, null, null, null, null, null);
    }

    /** Whether its instances may still be sold at {@code when}: up to and including the sell-by date, if any. */
    public boolean isSellableAt(Instant when) {
        Objects.requireNonNull(when, "when");
        return sellBy == null || !when.isAfter(sellBy);
    }

    /** Whether its instances may still be used at {@code when}: up to and including the use-by date, if any. */
    public boolean isUsableAt(Instant when) {
        Objects.requireNonNull(when, "when");
        return useBy == null || !when.isAfter(useBy);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Batch that && batchIdentifier.equals(that.batchIdentifier);
    }

    @Override
    public int hashCode() {
        return batchIdentifier.hashCode();
    }
}
