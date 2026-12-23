package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssignedResponsibilityTest {

    private static final Responsibility REVIEWS = new Responsibility("Review juniors", "twice a year");
    private static final PartyRoleIdentifier ROLE = new PartyRoleIdentifier("role-1");

    @Test
    @DisplayName("§5.8 an assigned responsibility takes its name and description from its responsibility")
    void nameAndDescriptionComeFromTheResponsibility() {
        PartySignature byAcme = new PartySignature(new PartyIdentifier("acme"), Instant.EPOCH, "annual review", null);
        AssignedResponsibility assigned =
                new AssignedResponsibility(REVIEWS, ROLE, false, ValidityPeriod.from(Instant.EPOCH), byAcme);

        assertThat(assigned.name()).isEqualTo("Review juniors");
        assertThat(assigned.description()).isEqualTo("twice a year");
        assertThat(assigned.assignedBy()).isEqualTo(byAcme);
    }

    @Test
    void theSignatureIsOptional() {
        assertThat(new AssignedResponsibility(REVIEWS, ROLE, true, ValidityPeriod.ALWAYS, null).assignedBy()).isNull();
    }

    @Test
    void needsResponsibilityRoleAndPeriod() {
        assertThatThrownBy(() -> new AssignedResponsibility(null, ROLE, false, ValidityPeriod.ALWAYS, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AssignedResponsibility(REVIEWS, null, false, ValidityPeriod.ALWAYS, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AssignedResponsibility(REVIEWS, ROLE, false, null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
