package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartySummaryTest {

    @Test
    @DisplayName("§5.11 a summary always has a name and an address")
    void requiresNameAndAddress() {
        assertThatThrownBy(() -> new PartySummary(null, null, " ", "1 High St", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PartySummary(null, null, null, "1 High St", null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("name");
        assertThatThrownBy(() -> new PartySummary(null, null, "Alice Smith", null, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("address");
    }

    @Test
    @DisplayName("§5.11 a summary may not know the party's identifier")
    void identifiersAndContactDetailsAreOptional() {
        PartySummary summary = new PartySummary(null, null, "Alice Smith", "1 High St, London", null, null);

        assertThat(summary.identifier()).isNull();
        assertThat(summary.roleIdentifier()).isNull();
        assertThat(summary.telephoneNumber()).isNull();
        assertThat(summary.emailAddress()).isNull();
    }
}
