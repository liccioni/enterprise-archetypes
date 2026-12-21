package dev.archetypes.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IdentifierTest {

    @Test
    @DisplayName("§7.8 a product identifier is unique text")
    void productIdentifier() {
        assertThat(new ProductIdentifier("9780201770605").identifier()).isEqualTo("9780201770605");
        assertThat(new ProductIdentifier("0-201-77060-1")).isEqualTo(new ProductIdentifier("0-201-77060-1"));
        assertThat(new ProductIdentifier("WIDGET-1.2")).isNotEqualTo(new ProductIdentifier("WIDGET-1"));
        assertThatThrownBy(() -> new ProductIdentifier(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductIdentifier("WIDGET 1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductIdentifier(null)).isInstanceOf(NullPointerException.class);
        assertThat(ProductIdentifier.random()).isNotEqualTo(ProductIdentifier.random());
    }

    @Test
    @DisplayName("§7.9 a serial number identifies one instance")
    void serialNumber() {
        assertThat(new SerialNumber("SN-0001")).isEqualTo(new SerialNumber("SN-0001"));
        assertThatThrownBy(() -> new SerialNumber("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SerialNumber("SN 1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SerialNumber(null)).isInstanceOf(NullPointerException.class);
        assertThat(SerialNumber.random()).isNotEqualTo(SerialNumber.random());
    }

    @Test
    @DisplayName("§7.9 a batch identifier identifies one batch")
    void batchIdentifier() {
        assertThat(new BatchIdentifier("B-2026-12-04")).isEqualTo(new BatchIdentifier("B-2026-12-04"));
        assertThatThrownBy(() -> new BatchIdentifier(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BatchIdentifier("B 1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BatchIdentifier(null)).isInstanceOf(NullPointerException.class);
        assertThat(BatchIdentifier.random()).isNotEqualTo(BatchIdentifier.random());
    }
}
