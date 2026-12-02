package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleOverrideTest {

    private static final Instant WHEN = Instant.parse("2026-11-19T10:00:00Z");
    private static final PartySignature CLERK = new PartySignature(new PartyIdentifier("clerk"), WHEN, null, null);
    private static final PartySignature MANAGER = new PartySignature(new PartyIdentifier("manager"), WHEN, null, null);

    @Test
    @DisplayName("§12.20 an override records what, why, when and who")
    void recordsTheAuditTrail() {
        List<PartySignature> authorizers = new ArrayList<>(List.of(MANAGER));
        RuleOverride override = new RuleOverride("adult", true, "work experience", WHEN, CLERK, authorizers);
        authorizers.clear();

        assertThat(override.ruleName()).isEqualTo("adult");
        assertThat(override.override()).isTrue();
        assertThat(override.why()).isEqualTo("work experience");
        assertThat(override.when()).isEqualTo(WHEN);
        assertThat(override.raisedBy()).isEqualTo(CLERK);
        assertThat(override.authorizedBy()).containsExactly(MANAGER);
        assertThat(new RuleOverride("adult", true, "why", WHEN, CLERK, null).authorizedBy()).isEmpty();
    }

    @Test
    @DisplayName("§12.20 an override can't be anonymous or unexplained")
    void requiresWhoWhenAndWhy() {
        assertThatThrownBy(() -> new RuleOverride("adult", true, "why", WHEN, null, List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("raisedBy");
        assertThatThrownBy(() -> new RuleOverride("adult", true, "why", null, CLERK, List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("when");
        assertThatThrownBy(() -> new RuleOverride("adult", true, " ", WHEN, CLERK, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RuleOverride(" ", true, "why", WHEN, CLERK, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        List<PartySignature> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new RuleOverride("adult", true, "why", WHEN, CLERK, withNull))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("authorizedBy");
    }
}
