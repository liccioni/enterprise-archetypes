package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.Address;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.InMemoryPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CustomerCommunicationManagerTest {

    private static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-01T11:00:00Z");
    private static final Instant T4 = Instant.parse("2026-12-01T12:00:00Z");
    private static final Address CUSTOMER_EMAIL = new EmailAddress("bob@example.com");
    private static final Address SUPPORT_EMAIL = new EmailAddress("support@acme.example");

    private final PartyManager parties = new InMemoryPartyManager();
    private final PartyRelationshipManager roles = new InMemoryPartyRelationshipManager(parties);
    private final CustomerCommunicationManager manager = new InMemoryCustomerCommunicationManager(roles);

    private PartyRoleIdentifier bob;
    private PartyRoleIdentifier carol;
    private PartyRoleIdentifier dan;
    private PartyRoleIdentifier eve;

    @BeforeEach
    void assignRoles() {
        bob = role("bob", "Bob", "Jones", CrmRoleTypes.CUSTOMER.name());
        carol = role("carol", "Carol", "White", CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE.name());
        dan = role("dan", "Dan", "Brown", CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE.name());
        eve = role("eve", "Eve", "Green", CrmRoleTypes.CUSTOMER_AGENT.name());
    }

    private PartyRoleIdentifier role(String id, String given, String family, String typeName) {
        Person person = Person.of(new PartyIdentifier(id), PersonName.of(given, family));
        parties.addParty(person);
        var type = switch (typeName) {
            case CrmRoleTypes.CUSTOMER_NAME -> CrmRoleTypes.CUSTOMER;
            case CrmRoleTypes.CUSTOMER_AGENT_NAME -> CrmRoleTypes.CUSTOMER_AGENT;
            default -> CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE;
        };
        return roles.assignRole(person.id(), type).id();
    }

    private static Communication fromCustomerSide(
            String id, PartyRoleIdentifier from, PartyRoleIdentifier to, Instant when, String previous) {
        return new Communication(new CommunicationIdentifier(id), from, to, Set.of(), CUSTOMER_EMAIL, SUPPORT_EMAIL,
                when, true, "message " + id, null, previous == null ? null : new CommunicationIdentifier(previous),
                null, List.of());
    }

    private static Communication fromRepresentative(
            String id, PartyRoleIdentifier from, PartyRoleIdentifier to, Instant when, String previous,
            Routing routing) {
        return new Communication(new CommunicationIdentifier(id), from, to, Set.of(), SUPPORT_EMAIL, CUSTOMER_EMAIL,
                when, false, "message " + id, null, previous == null ? null : new CommunicationIdentifier(previous),
                routing, List.of());
    }

    private CustomerServiceCase openDamageCase() {
        return manager.openCase("Widgets arrived damaged", null, bob, carol, "high", "damage",
                "widgets arrived damaged", fromCustomerSide("c-1", bob, carol, T1, null));
    }

    private static void assertRuleViolation(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§6.6"));
    }

    @Test
    @DisplayName("§6.6 opening a case records its first communication in its first thread")
    void openCase() {
        CustomerServiceCase serviceCase = openDamageCase();

        assertThat(serviceCase.start()).isEqualTo(T1);
        assertThat(serviceCase.isOpen()).isTrue();
        assertThat(serviceCase.raisedBy()).isEqualTo(bob);
        assertThat(serviceCase.caseManager()).isEqualTo(carol);
        assertThat(serviceCase.threads()).singleElement().satisfies(thread -> {
            assertThat(thread.topicName()).isEqualTo("damage");
            assertThat(thread.start()).isEqualTo(T1);
            assertThat(thread.communications()).extracting(c -> c.id().identifier()).containsExactly("c-1");
        });
        assertThat(manager.findCase(serviceCase.id())).contains(serviceCase);
    }

    @Test
    @DisplayName("§6.6 a case is raised by a customer or their agent and managed by a representative")
    void whoRaisesAndManages() {
        assertRuleViolation(() -> manager.openCase("x", null, carol, dan, "low", "t", null,
                fromRepresentative("c-1", carol, dan, T1, null, new Routing("passing on", false))));
        assertRuleViolation(() -> manager.openCase("x", null, bob, bob, "low", "t", null,
                fromCustomerSide("c-1", bob, carol, T1, null)));
        assertThatThrownBy(() -> manager.openCase("x", null, PartyRoleIdentifier.random(), carol, "low", "t", null,
                fromCustomerSide("c-1", bob, carol, T1, null)))
                .isInstanceOf(NoSuchElementException.class);

        CustomerServiceCase viaAgent = manager.openCase("x", null, eve, carol, "low", "t", null,
                fromCustomerSide("c-2", eve, carol, T1, null));
        assertThat(viaAgent.raisedBy()).isEqualTo(eve);
    }

    @Test
    @DisplayName("§6.6 a communication joins the customer side to a representative")
    void whoMayTalkToWhom() {
        CustomerServiceCase serviceCase = openDamageCase();

        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromCustomerSide("c-2", bob, eve, T2, null)));
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-3", carol, dan, T2, null, null)));
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-4", carol, bob, T2, null, new Routing("passing on", false))));
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage",
                new Communication(new CommunicationIdentifier("c-8"), bob, carol, Set.of(), CUSTOMER_EMAIL,
                        SUPPORT_EMAIL, T2, true, "please pass this on", null, null, new Routing("passing on", false),
                        List.of())));
        assertThatThrownBy(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromCustomerSide("c-5", PartyRoleIdentifier.random(), carol, T2, null)))
                .isInstanceOf(NoSuchElementException.class);

        CustomerServiceCase routed = manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-6", carol, dan, T2, "c-1", new Routing("needs a supervisor", true)));
        CustomerServiceCase replied = manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-7", dan, bob, T3, "c-6", null));

        assertThat(routed.thread("damage").orElseThrow().communications()).hasSize(2);
        assertThat(replied.thread("damage").orElseThrow().communications()).hasSize(3);
    }

    @Test
    @DisplayName("§6.6 the recorded date must match the initiator")
    void dateMatchesInitiator() {
        CustomerServiceCase serviceCase = openDamageCase();
        Communication wrongDate = new Communication(new CommunicationIdentifier("c-2"), bob, carol, Set.of(),
                CUSTOMER_EMAIL, SUPPORT_EMAIL, T2, false, "x", null, null, null, List.of());
        Communication wrongDateFromCarol = new Communication(new CommunicationIdentifier("c-3"), carol, bob,
                Set.of(), SUPPORT_EMAIL, CUSTOMER_EMAIL, T2, true, "x", null, null, null, List.of());

        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage", wrongDate));
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage", wrongDateFromCarol));
    }

    @Test
    @DisplayName("§6.6 replies form a tree within a thread")
    void repliesFormATree() {
        CustomerServiceCase serviceCase = openDamageCase();
        manager.addCommunication(serviceCase.id(), "damage", fromRepresentative("c-2", carol, bob, T2, "c-1", null));
        manager.addCommunication(serviceCase.id(), "damage", fromRepresentative("c-3", dan, bob, T3, "c-1", null));
        manager.startNewThread(serviceCase.id(), "billing", null, fromCustomerSide("c-4", bob, carol, T3, null));

        assertThat(manager.nextCommunications(serviceCase.id(), new CommunicationIdentifier("c-1")))
                .extracting(c -> c.id().identifier()).containsExactly("c-2", "c-3");
        assertThat(manager.nextCommunications(serviceCase.id(), new CommunicationIdentifier("c-2"))).isEmpty();
        CustomerServiceCase unprompted = manager.addCommunication(serviceCase.id(), "damage",
                fromCustomerSide("c-8", bob, carol, T4, null));
        assertThat(unprompted.thread("damage").orElseThrow().communications())
                .extracting(c -> c.id().identifier()).containsExactly("c-1", "c-2", "c-3", "c-8");
        assertThat(manager.nextCommunications(serviceCase.id(), new CommunicationIdentifier("c-1")))
                .extracting(c -> c.id().identifier()).containsExactly("c-2", "c-3");
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "billing",
                fromRepresentative("c-5", carol, bob, T4, "c-1", null)));
        assertThatThrownBy(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-6", carol, bob, T4, "c-404", null)))
                .isInstanceOf(NoSuchElementException.class);
        assertRuleViolation(() -> manager.startNewThread(serviceCase.id(), "returns", null,
                fromCustomerSide("c-7", bob, carol, T4, "c-1")));
        assertThatThrownBy(() -> manager.nextCommunications(serviceCase.id(), new CommunicationIdentifier("c-404")))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§6.6 closed threads and cases take no more communications")
    void closedThreadsAndCases() {
        CustomerServiceCase serviceCase = openDamageCase();
        manager.startNewThread(serviceCase.id(), "billing", null, fromCustomerSide("c-2", bob, carol, T2, null));
        PartySignature carolSigns = new PartySignature(new PartyIdentifier("carol"), T2, null, null);

        CustomerServiceCase threadEnded = manager.endThread(serviceCase.id(), "billing", T2, carolSigns);

        assertThat(threadEnded.thread("billing").orElseThrow().isOpen()).isFalse();
        assertThat(threadEnded.thread("billing").orElseThrow().terminator()).isEqualTo(carolSigns);
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "billing",
                fromRepresentative("c-3", carol, bob, T3, null, null)));
        assertRuleViolation(() -> manager.endThread(serviceCase.id(), "billing", T3, null));

        CustomerServiceCase closed = manager.closeCase(serviceCase.id(), T4);

        assertThat(closed.isOpen()).isFalse();
        assertThat(closed.end()).isEqualTo(T4);
        assertThat(closed.thread("damage").orElseThrow().end()).isEqualTo(T4);
        assertThat(closed.thread("billing").orElseThrow().end()).isEqualTo(T2);
        assertRuleViolation(() -> manager.startNewThread(serviceCase.id(), "returns", null,
                fromCustomerSide("c-4", bob, carol, T4, null)));
        assertRuleViolation(() -> manager.addCommunication(serviceCase.id(), "damage",
                fromRepresentative("c-5", carol, bob, T4, null, null)));
        assertRuleViolation(() -> manager.closeCase(serviceCase.id(), T4));
        assertRuleViolation(() -> manager.addAction(serviceCase.id(), new CommunicationIdentifier("c-1"),
                Action.pending("Check", T4)));
    }

    @Test
    @DisplayName("§6.6 thread topics are unique within a case")
    void topicsUnique() {
        CustomerServiceCase serviceCase = openDamageCase();

        assertThatThrownBy(() -> manager.startNewThread(serviceCase.id(), "damage", null,
                fromCustomerSide("c-2", bob, carol, T2, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manager.addCommunication(serviceCase.id(), "unknown",
                fromCustomerSide("c-3", bob, carol, T2, null)))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§6.7 actions are added to a communication in its case")
    void actions() {
        CustomerServiceCase serviceCase = openDamageCase();
        CommunicationIdentifier first = new CommunicationIdentifier("c-1");

        manager.addAction(serviceCase.id(), first, Action.pending("Send replacement widgets", T2));
        CustomerServiceCase recorded = manager.recordOutcome(serviceCase.id(), first, 0,
                new Outcome("Replacement sent", null, List.of()));

        Communication communication = recorded.thread("damage").orElseThrow().communications().getFirst();
        assertThat(communication.actions()).singleElement().satisfies(action ->
                assertThat(action.actualOutcomes()).extracting(Outcome::description)
                        .containsExactly("Pending", "Replacement sent"));
        assertThatThrownBy(() -> manager.addAction(serviceCase.id(), new CommunicationIdentifier("c-404"),
                Action.pending("Check", T2)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.addAction(CustomerServiceCaseIdentifier.random(), first,
                Action.pending("Check", T2)))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§6.7 an action changes only the communication it's added to")
    void actionsChangeOneCommunication() {
        CustomerServiceCase serviceCase = openDamageCase();
        manager.addCommunication(serviceCase.id(), "damage", fromRepresentative("c-2", carol, bob, T2, "c-1", null));

        CustomerServiceCase recorded = manager.addAction(serviceCase.id(), new CommunicationIdentifier("c-2"),
                Action.pending("Send replacement widgets", T2));

        assertThat(recorded.thread("damage").orElseThrow().communications())
                .extracting(c -> c.id().identifier(), c -> c.actions().size())
                .containsExactly(tuple("c-1", 0),
                        tuple("c-2", 1));
    }

    @Test
    @DisplayName("§6.5 a communication's participants are roles the manager knows")
    void participantsAreKnownRoles() {
        CustomerServiceCase serviceCase = openDamageCase();
        PartyRoleIdentifier unknown = PartyRoleIdentifier.random();
        Communication withDan = new Communication(new CommunicationIdentifier("c-2"), carol, bob, Set.of(dan),
                SUPPORT_EMAIL, CUSTOMER_EMAIL, T2, false, "copying Dan", null,
                new CommunicationIdentifier("c-1"), null, List.of());
        Communication withStranger = new Communication(new CommunicationIdentifier("c-3"), carol, bob,
                Set.of(unknown), SUPPORT_EMAIL, CUSTOMER_EMAIL, T3, false, "copying a stranger", null, null, null,
                List.of());

        assertThat(manager.addCommunication(serviceCase.id(), "damage", withDan).thread("damage").orElseThrow()
                .communications()).extracting(Communication::participants).last().isEqualTo(Set.of(dan));
        assertThatThrownBy(() -> manager.addCommunication(serviceCase.id(), "damage", withStranger))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("no role " + unknown.identifier());
    }

    @Test
    @DisplayName("§6.4 the manager finds cases by who raised them")
    void casesRaisedBy() {
        CustomerServiceCase first = openDamageCase();
        CustomerServiceCase second = manager.openCase("Invoice wrong", null, bob, dan, "low", "billing", null,
                fromCustomerSide("c-2", bob, dan, T2, null));
        manager.openCase("On Bob's behalf", null, eve, carol, "low", "agent", null,
                fromCustomerSide("c-3", eve, carol, T3, null));

        assertThat(manager.casesRaisedBy(bob)).containsExactly(first, second);
        assertThat(manager.casesRaisedBy(carol)).isEmpty();
        assertThat(manager.findCase(CustomerServiceCaseIdentifier.random())).isEmpty();
    }

    @Test
    @DisplayName("§6.5 communication ids are unique across all cases")
    void communicationIdsUnique() {
        openDamageCase();

        assertThatThrownBy(() -> manager.openCase("Again", null, bob, carol, "low", "again", null,
                fromCustomerSide("c-1", bob, carol, T2, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
