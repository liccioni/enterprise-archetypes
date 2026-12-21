package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CustomerServiceCaseTest {

    private static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T15:00:00Z");
    private static final PartyRoleIdentifier BOB = new PartyRoleIdentifier("bob-customer");
    private static final PartyRoleIdentifier CAROL = new PartyRoleIdentifier("carol-csr");
    private static final CustomerServiceCaseIdentifier CASE_ID = new CustomerServiceCaseIdentifier("case-1");

    private static Communication communication(String id) {
        return new Communication(new CommunicationIdentifier(id), BOB, CAROL, Set.of(),
                new EmailAddress("bob@example.com"), new EmailAddress("support@acme.example"), T1, true, "Hello",
                null, null, null, List.of());
    }

    private static CommunicationThread thread(String topic) {
        return new CommunicationThread(topic, null, T1, null, null, List.of(communication("c-" + topic)));
    }

    @Test
    @DisplayName("§6.6 a thread holds at least one communication and is open until it ends")
    void thread() {
        CommunicationThread open = thread("damage");
        CommunicationThread ended = new CommunicationThread("damage", "widgets arrived damaged", T1, T2,
                new PartySignature(new PartyIdentifier("carol"), T2, null, null), open.communications());

        assertThat(open.isOpen()).isTrue();
        assertThat(ended.isOpen()).isFalse();
        assertThatThrownBy(() -> new CommunicationThread("damage", null, T1, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CommunicationThread(" ", null, T1, null, null, open.communications()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CommunicationThread("damage", null, T2, T1, null, open.communications()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CommunicationThread("damage", null, T1, null,
                new PartySignature(new PartyIdentifier("carol"), T2, null, null), open.communications()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Table 6.2 a case has a title, priority, who raised it, who manages it and at least one thread")
    void caseParts() {
        CustomerServiceCase serviceCase = new CustomerServiceCase(CASE_ID, "Widgets arrived damaged", null, BOB,
                CAROL, "high", T1, null, List.of(thread("damage")));

        assertThat(serviceCase.isOpen()).isTrue();
        assertThat(serviceCase.thread("damage")).isPresent();
        assertThat(serviceCase.thread("billing")).isEmpty();
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, "high", T1, null,
                List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, " ", T1, null,
                List.of(thread("damage"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, null, CAROL, "high", T1, null,
                List.of(thread("damage"))))
                .isInstanceOf(NullPointerException.class).hasMessage("raisedBy");
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, "high", T2, T1,
                List.of(thread("damage"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("end must not be before start");
    }

    @Test
    @DisplayName("§6.6 thread topics are unique within a case")
    void topicsUnique() {
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, "high", T1, null,
                List.of(thread("damage"), new CommunicationThread("damage", null, T1, null, null,
                        List.of(communication("c-other"))))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.6 a closed case has no open threads")
    void closedCaseHasNoOpenThreads() {
        assertThatThrownBy(() -> new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, "high", T1, T2,
                List.of(thread("damage"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Table 6.2 cases have identity")
    void identity() {
        CustomerServiceCase first = new CustomerServiceCase(CASE_ID, "x", null, BOB, CAROL, "high", T1, null,
                List.of(thread("damage")));
        CustomerServiceCase renamed = new CustomerServiceCase(CASE_ID, "y", null, BOB, CAROL, "low", T1, null,
                List.of(thread("damage")));

        assertThat(renamed).isEqualTo(first).hasSameHashCodeAs(first);
        assertThat(first).isNotEqualTo(new CustomerServiceCase(new CustomerServiceCaseIdentifier("case-2"), "x",
                null, BOB, CAROL, "high", T1, null, List.of(thread("damage")))).isNotEqualTo(CASE_ID);
        assertThat(CustomerServiceCaseIdentifier.random()).isNotEqualTo(CustomerServiceCaseIdentifier.random());
        assertThatThrownBy(() -> new CustomerServiceCaseIdentifier("case 1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("identifier must be letters, digits and hyphens: case 1");
    }
}
