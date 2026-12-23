package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.rule.RuleContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CapabilitiesTest {

    private static final PartyIdentifier ALICE = new PartyIdentifier("alice");

    @Test
    @DisplayName("§5.9 a party with no recorded capabilities has no facts")
    void noneHasNoFacts() {
        Capabilities none = Capabilities.none(ALICE);

        assertThat(none.party()).isEqualTo(ALICE);
        assertThat(none.facts().elements()).isEmpty();
        assertThat(none.facts().name()).isEqualTo("capabilities of alice");
    }

    @Test
    void needsPartyAndFacts() {
        assertThatThrownBy(() -> new Capabilities(null, RuleContext.named("x")))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Capabilities(ALICE, null)).isInstanceOf(NullPointerException.class);
    }
}
