package dev.archetypes.example.persistence.party;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.product.ProductIdentifier;
import org.junit.jupiter.api.Test;

class ThingsTest {

    /** A host's own identifier type that happens to share a library type's simple name. */
    record SerialNumber(String identifier) implements UniqueIdentifier {}

    @Test
    void aLibraryIdentifierHasAKind() {
        assertThat(Things.kindOf(new ProductIdentifier("p"))).contains("ProductIdentifier");
        assertThat(Things.of("ProductIdentifier", "p")).contains(new ProductIdentifier("p"));
    }

    @Test
    void aHostsIdentifierHasNone() {
        assertThat(Things.kindOf(new SerialNumber("s"))).isEmpty();
        assertThat(Things.kindOf(() -> "anonymous")).isEmpty();
        assertThat(Things.of("Mystery", "m")).isEmpty();
    }
}
