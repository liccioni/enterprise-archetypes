package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.Address;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CommunicationTest {

    private static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    private static final PartyRoleIdentifier BOB = new PartyRoleIdentifier("bob-customer");
    private static final PartyRoleIdentifier CAROL = new PartyRoleIdentifier("carol-csr");
    private static final PartyRoleIdentifier DAN = new PartyRoleIdentifier("dan-csr");
    private static final Address BOB_EMAIL = new EmailAddress("bob@example.com");
    private static final Address SUPPORT_EMAIL = new EmailAddress("support@acme.example");
    private static final CommunicationIdentifier ID = new CommunicationIdentifier("c-1");

    private static Communication fromBob() {
        return new Communication(ID, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "My widgets arrived damaged", null, null, null, List.of());
    }

    @Test
    @DisplayName("§6.5 a communication joins two roles from one address to another")
    void mandatoryParts() {
        Communication communication = fromBob();

        assertThat(communication.supplier()).isEqualTo(BOB);
        assertThat(communication.client()).isEqualTo(CAROL);
        assertThat(communication.fromAddress()).isEqualTo(BOB_EMAIL);
        assertThat(communication.toAddress()).isEqualTo(SUPPORT_EMAIL);
        assertThat(communication.content()).isEqualTo("My widgets arrived damaged");
        assertThatThrownBy(() -> new Communication(null, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("id");
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(), null, SUPPORT_EMAIL, T1, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("fromAddress");
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, null, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("when");
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                " ", null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", " ", null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.6 the initiator is on the supplier side")
    void initiatorIsTheSupplier() {
        assertThatThrownBy(() -> new Communication(ID, BOB, BOB, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(BOB), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(CAROL), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        Communication withObserver = new Communication(ID, BOB, CAROL, Set.of(DAN), BOB_EMAIL, SUPPORT_EMAIL, T1,
                true, "x", null, null, null, List.of());
        assertThat(withObserver.participants()).containsExactly(DAN);
    }

    @Test
    @DisplayName("§6.6 the initiator decides which date is recorded")
    void initiatorDecidesTheDate() {
        Communication received = fromBob();
        Communication sent = new Communication(ID, CAROL, BOB, Set.of(), SUPPORT_EMAIL, BOB_EMAIL, T1, false,
                "Sorry to hear that", null, null, null, List.of());

        assertThat(received.dateReceived()).contains(T1);
        assertThat(received.dateSent()).isEmpty();
        assertThat(sent.dateSent()).contains(T1);
        assertThat(sent.dateReceived()).isEmpty();
    }

    @Test
    @DisplayName("§6.5 a routing carries a reason and whether it escalates")
    void routing() {
        Routing escalation = new Routing("needs a supervisor", true);
        Communication routed = new Communication(new CommunicationIdentifier("c-2"), CAROL, DAN, Set.of(),
                SUPPORT_EMAIL, SUPPORT_EMAIL, T1, false, "Please take this one", null, ID, escalation, List.of());

        assertThat(routed.routing()).isEqualTo(escalation);
        assertThat(routed.routing().isEscalation()).isTrue();
        assertThat(routed.previous()).isEqualTo(ID);
        assertThatThrownBy(() -> new Routing(" ", false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Routing(null, false)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§6.6 a communication may reply to a previous one, but not to itself")
    void previous() {
        assertThatThrownBy(() -> new Communication(ID, BOB, CAROL, Set.of(), BOB_EMAIL, SUPPORT_EMAIL, T1, true,
                "x", null, ID, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.7 a communication generates actions")
    void generatesActions() {
        Communication original = fromBob();
        Communication withAction = original.withAction(Action.pending("Send replacement widgets", T1));

        Communication recorded = withAction.withActualOutcome(0, new Outcome("Replacement sent", null, List.of()));

        assertThat(recorded.actions()).singleElement().satisfies(action ->
                assertThat(action.actualOutcomes()).extracting(Outcome::description)
                        .containsExactly("Pending", "Replacement sent"));
        assertThat(withAction.actions().getFirst().actualOutcomes()).hasSize(1);
        assertThat(original.actions()).isEmpty();
        assertThatThrownBy(() -> withAction.withActualOutcome(1, new Outcome("x", null, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withAction.withActualOutcome(-1, new Outcome("x", null, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.5 communications have identity: versions with the same id are equal")
    void identity() {
        Communication original = fromBob();
        Communication changed = original.withAction(Action.pending("Check", T1));
        Set<PartyRoleIdentifier> participants = new HashSet<>(Set.of(DAN));
        Communication copied = new Communication(new CommunicationIdentifier("c-3"), BOB, CAROL, participants,
                BOB_EMAIL, SUPPORT_EMAIL, T1, true, "x", null, null, null, List.of());
        participants.clear();

        assertThat(changed).isEqualTo(original).hasSameHashCodeAs(original);
        assertThat(copied).isNotEqualTo(original);
        assertThat(original).isNotEqualTo(original.id());
        assertThat(copied.participants()).containsExactly(DAN);
        assertThat(CommunicationIdentifier.random()).isNotEqualTo(CommunicationIdentifier.random());
        assertThatThrownBy(() -> new CommunicationIdentifier("not ok")).isInstanceOf(IllegalArgumentException.class);
    }
}
