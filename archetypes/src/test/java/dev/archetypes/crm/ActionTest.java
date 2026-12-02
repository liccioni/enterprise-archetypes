package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ActionTest {

    private static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T15:00:00Z");
    private static final Outcome PENDING = new Outcome("Pending", null, List.of());
    private static final PartySignature CAROL = new PartySignature(new PartyIdentifier("carol"), T1, null, null);

    @Test
    @DisplayName("§6.7 an action needs at least one actual outcome")
    void needsAnActualOutcome() {
        assertThatThrownBy(() -> new Action("Check despatch status", null, ActionStatus.OPEN, T1, null, null,
                List.of(), List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        Action action = Action.pending("Check despatch status", T1);

        assertThat(action.status()).isEqualTo(ActionStatus.PENDING);
        assertThat(action.start()).isEqualTo(T1);
        assertThat(action.end()).isNull();
        assertThat(action.actualOutcomes()).containsExactly(PENDING);
    }

    @Test
    @DisplayName("§6.7 possible outcomes can be listed in advance")
    void possibleOutcomes() {
        Outcome despatched = new Outcome("Goods despatched", null, List.of());
        Outcome notDespatched = new Outcome("Goods not despatched", null, List.of());
        Action action = new Action("Check despatch status", null, ActionStatus.OPEN, T1, null, null, List.of(),
                List.of(despatched, notDespatched), List.of(PENDING));

        Action recorded = action.withActualOutcome(despatched);

        assertThat(recorded.possibleOutcomes()).containsExactly(despatched, notDespatched);
        assertThat(recorded.actualOutcomes()).containsExactly(PENDING, despatched);
        assertThat(action.actualOutcomes()).containsExactly(PENDING);
    }

    @Test
    @DisplayName("§6.7 a closed action has an end, not before its start")
    void closedActionHasAnEnd() {
        assertThatThrownBy(() -> new Action("Check", null, ActionStatus.CLOSED, T1, null, null, List.of(), List.of(),
                List.of(PENDING)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Action("Check", null, ActionStatus.CLOSED, T2, T1, null, List.of(), List.of(),
                List.of(PENDING)))
                .isInstanceOf(IllegalArgumentException.class);

        Action closed = Action.pending("Check", T1).close(T2);

        assertThat(closed.status()).isEqualTo(ActionStatus.CLOSED);
        assertThat(closed.end()).isEqualTo(T2);
        assertThatThrownBy(() -> Action.pending("Check", T2).close(T1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.7 actions and outcomes can be signed off")
    void signedOff() {
        List<PartySignature> approvers = new ArrayList<>(List.of(CAROL));
        Outcome outcome = new Outcome("Refund agreed", "goods lost in transit", approvers);
        Action action = new Action("Refund", "customer complaint", ActionStatus.OPEN, T1, null, CAROL, approvers,
                List.of(), List.of(outcome));
        approvers.clear();

        assertThat(action.initiator()).isEqualTo(CAROL);
        assertThat(action.approvers()).containsExactly(CAROL);
        assertThat(outcome.approvers()).containsExactly(CAROL);
        assertThat(outcome.reason()).isEqualTo("goods lost in transit");
    }

    @Test
    @DisplayName("§6.7 descriptions are required and reasons, when given, are not blank")
    void blankText() {
        assertThatThrownBy(() -> Action.pending(" ", T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Outcome(" ", null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Outcome("Done", " ", List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Action("Check", " ", ActionStatus.OPEN, T1, null, null, List.of(), List.of(),
                List.of(PENDING)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Action("Check", null, null, T1, null, null, List.of(), List.of(),
                List.of(PENDING)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("status");
    }
}
