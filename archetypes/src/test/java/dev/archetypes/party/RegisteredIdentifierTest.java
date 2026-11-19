package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.common.ValidityPeriod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RegisteredIdentifierTest {

    @Test
    @DisplayName("§4.7 a registered identifier needs an issuing authority")
    void requiresAuthority() {
        assertThatThrownBy(() -> new RegisteredIdentifier("GB123456789", "VAT", null, ValidityPeriod.ALWAYS))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("registrationAuthority");
    }

    @Test
    @DisplayName("§4.7 a registered identifier has a value and a validity")
    void requiresIdentifierAndValidity() {
        assertThatThrownBy(() -> new RegisteredIdentifier(" ", "VAT", "HMRC", ValidityPeriod.ALWAYS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegisteredIdentifier("GB123456789", "VAT", "HMRC", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("validity");
    }

    @Test
    void typeIsOptional() {
        assertThat(new RegisteredIdentifier("GB123456789", null, "HMRC", ValidityPeriod.ALWAYS).type()).isNull();
    }

    @Test
    @DisplayName("§4.7 a registered identifier isn't guaranteed unique")
    void isNotAUniqueIdentifier() {
        assertThat(UniqueIdentifier.class.isAssignableFrom(RegisteredIdentifier.class)).isFalse();
    }
}
