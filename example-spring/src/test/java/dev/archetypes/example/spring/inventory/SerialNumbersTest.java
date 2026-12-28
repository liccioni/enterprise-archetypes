package dev.archetypes.example.spring.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import dev.archetypes.product.SerialNumber;
import java.util.List;
import org.junit.jupiter.api.Test;

class SerialNumbersTest {

    @Test
    void startsAtOneForAProductWithNoStock() {
        assertThat(SerialNumbers.next("WIDGET-1", List.of(), 3)).extracting(SerialNumber::identifier)
                .containsExactly("WIDGET-1-0001", "WIDGET-1-0002", "WIDGET-1-0003");
    }

    @Test
    void continuesAfterTheProductsHighestNumberAndIgnoresOtherProducts() {
        List<SerialNumber> existing = List.of(new SerialNumber("WIDGET-1-0019"), new SerialNumber("WIDGET-1-0002"),
                new SerialNumber("OTHER-0050"), new SerialNumber("WIDGET-1-special"));
        assertThat(SerialNumbers.next("WIDGET-1", existing, 2)).extracting(SerialNumber::identifier)
                .containsExactly("WIDGET-1-0020", "WIDGET-1-0021");
    }

    @Test
    void refusesACountBelowOne() {
        assertThatIllegalArgumentException().isThrownBy(() -> SerialNumbers.next("WIDGET-1", List.of(), 0));
    }
}
