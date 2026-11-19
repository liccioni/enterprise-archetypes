package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartyIdentifierTest {

    @Test
    @DisplayName("§4.6 a party identifier is never blank")
    void rejectsBlank() {
        assertThatThrownBy(() -> new PartyIdentifier(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PartyIdentifier(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("identifier");
    }

    @Test
    @DisplayName("§4.6 a party identifier is alphanumeric")
    void rejectsOtherCharacters() {
        assertThatThrownBy(() -> new PartyIdentifier("acme#1")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new PartyIdentifier("acme-1").identifier()).isEqualTo("acme-1");
        assertThat(PartyIdentifier.random().identifier()).isNotBlank();
    }

    @Test
    void randomIdentifiersDiffer() {
        assertThat(PartyIdentifier.random()).isNotEqualTo(PartyIdentifier.random());
    }
}
