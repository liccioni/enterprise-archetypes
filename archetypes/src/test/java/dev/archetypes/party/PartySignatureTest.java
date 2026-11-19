package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartySignatureTest {

    private static final PartyIdentifier ALICE = new PartyIdentifier("alice");
    private static final Instant NOW = Instant.parse("2026-11-11T10:00:00Z");

    @Test
    @DisplayName("§4.8 a signature names who signed and when")
    void requiresPartyAndTime() {
        assertThatThrownBy(() -> new PartySignature(null, NOW, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("partyIdentifier");
        assertThatThrownBy(() -> new PartySignature(ALICE, null, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("when");
    }

    @Test
    @DisplayName("§4.9 a signature may carry the host app's proof of identity")
    void reasonAndAuthenticationAreOptional() {
        PartyAuthentication password = new PartyAuthentication() {};
        PartySignature signature = new PartySignature(ALICE, NOW, "approved order", password);

        assertThat(signature.authentication()).isSameAs(password);
        assertThat(new PartySignature(ALICE, NOW, null, null).reason()).isNull();
    }
}
