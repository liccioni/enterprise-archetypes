package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrganizationNameTest {

    @Test
    @DisplayName("§4.16 an organization has a name")
    void requiresName() {
        assertThatThrownBy(() -> OrganizationName.of(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OrganizationName.of(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("name");
    }

    @Test
    void ofFillsDefaults() {
        OrganizationName name = OrganizationName.of("Acme Ltd");
        assertThat(name.name()).isEqualTo("Acme Ltd");
        assertThat(name.use()).isNull();
        assertThat(name.validity()).isEqualTo(ValidityPeriod.ALWAYS);
    }
}
