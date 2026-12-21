package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.MANAGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BatchTest {

    static final BatchIdentifier B1 = new BatchIdentifier("B-1");
    static final ProductIdentifier WIDGET = new ProductIdentifier("WIDGET-1");
    static final Instant PRODUCED = Instant.parse("2026-12-01T00:00:00Z");
    static final Instant SELL_BY = Instant.parse("2027-01-01T00:00:00Z");
    static final Instant USE_BY = Instant.parse("2027-02-01T00:00:00Z");

    static Batch dated() {
        return new Batch(B1, WIDGET, 120, PRODUCED, SELL_BY, USE_BY, null, null, null, "line 3", List.of(MANAGER));
    }

    @Test
    @DisplayName("§7.9 a batch tracks a number of instances of one product type")
    void minimal() {
        Batch batch = Batch.of(B1, WIDGET, 120);

        assertThat(batch.batchOf()).isEqualTo(WIDGET);
        assertThat(batch.numberInBatch()).isEqualTo(120);
        assertThat(batch.checkedBy()).isEmpty();
        assertThat(batch.dateProduced()).isNull();
        assertThat(batch.startSerialNumber()).isNull();
    }

    @Test
    @DisplayName("§7.9 a batch holds at least one instance")
    void numberInBatchAtLeastOne() {
        assertThatThrownBy(() -> Batch.of(B1, WIDGET, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.9");
        assertThatThrownBy(() -> Batch.of(B1, WIDGET, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§7.9 a batch needs an identifier and a product")
    void requiredFields() {
        assertThatThrownBy(() -> Batch.of(null, WIDGET, 1))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("batchIdentifier");
        assertThatThrownBy(() -> Batch.of(B1, null, 1))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("batchOf");
    }

    @Test
    @DisplayName("§7.9 a serial-number range has both ends or neither")
    void serialRange() {
        SerialNumber first = new SerialNumber("SN-001");
        SerialNumber last = new SerialNumber("SN-120");
        Batch ranged = new Batch(B1, WIDGET, 120, null, null, null, null, first, last, null, null);
        assertThat(ranged.startSerialNumber()).isEqualTo(first);
        assertThat(ranged.endSerialNumber()).isEqualTo(last);

        assertThatThrownBy(() -> new Batch(B1, WIDGET, 120, null, null, null, null, first, null, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.9");
        assertThatThrownBy(() -> new Batch(B1, WIDGET, 120, null, null, null, null, null, last, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.9");
    }

    @Test
    @DisplayName("§7.9 a batch can be sold up to its sell-by date and used up to its use-by date")
    void sellByAndUseBy() {
        Batch batch = dated();

        assertThat(batch.isSellableAt(SELL_BY.minusSeconds(1))).isTrue();
        assertThat(batch.isSellableAt(SELL_BY)).isTrue();
        assertThat(batch.isSellableAt(SELL_BY.plusSeconds(1))).isFalse();
        assertThat(batch.isUsableAt(USE_BY)).isTrue();
        assertThat(batch.isUsableAt(USE_BY.plusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("§7.9 without a sell-by or use-by date a batch is always sellable and usable")
    void undatedAlwaysSellable() {
        Batch batch = Batch.of(B1, WIDGET, 1);
        assertThat(batch.isSellableAt(Instant.MAX)).isTrue();
        assertThat(batch.isUsableAt(Instant.MAX)).isTrue();
        assertThatThrownBy(() -> batch.isSellableAt(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> batch.isUsableAt(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.9 a batch is checked by zero or more parties, and keeps its own copy of the list")
    void checkedBy() {
        List<PartySignature> signatures = new ArrayList<>(List.of(MANAGER));
        Batch batch = new Batch(B1, WIDGET, 1, null, null, null, null, null, null, null, signatures);
        signatures.clear();

        assertThat(batch.checkedBy()).containsExactly(MANAGER);
        assertThatThrownBy(() -> batch.checkedBy().add(MANAGER)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("§7.9 a batch is identified by its batch identifier")
    void identity() {
        assertThat(dated()).isEqualTo(Batch.of(B1, WIDGET, 5)).hasSameHashCodeAs(Batch.of(B1, WIDGET, 5));
        assertThat(dated()).isNotEqualTo(Batch.of(new BatchIdentifier("B-2"), WIDGET, 120));
    }
}
