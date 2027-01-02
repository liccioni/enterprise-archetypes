package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.crm.Communication;
import dev.archetypes.example.spring.crm.JpaCustomerCommunicationManager;
import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * With the demo on, Bob has a delivery case open with Alice, and Carol is a second representative (Phase 15).
 *
 * <p>The extra property gives this test its own context, as in {@link EmploymentRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true",
        "spring.application.name=customer-service-runner-test"})
class CustomerServiceRunnerTest {

    @Autowired
    PartyManager parties;

    @Autowired
    JpaPartyRelationshipManager roles;

    @Autowired
    JpaCustomerCommunicationManager crm;

    @Test
    void bobHasOneOpenDeliveryCase() {
        assertThat(crm.allCases()).singleElement().satisfies(serviceCase -> {
            assertThat(serviceCase.title()).isEqualTo("Widgets arrived late");
            assertThat(serviceCase.priority()).isEqualTo("high");
            assertThat(serviceCase.isOpen()).isTrue();
            assertThat(roles.findRole(serviceCase.raisedBy()).orElseThrow().type().name()).isEqualTo("Customer");
            assertThat(roles.findRole(serviceCase.caseManager()).orElseThrow().type().name())
                    .isEqualTo("Customer service representative");
            assertThat(serviceCase.threads()).singleElement().satisfies(thread -> {
                assertThat(thread.topicName()).isEqualTo("delivery");
                assertThat(thread.communications()).hasSize(2);
                Communication first = thread.communications().get(0);
                Communication second = thread.communications().get(1);
                assertThat(first.initiatedByCustomerSide()).isTrue();
                assertThat(second.previous()).isEqualTo(first.id());
                assertThat(first.actions()).isEmpty();
                assertThat(second.actions()).singleElement()
                        .satisfies(action -> assertThat(action.description()).isEqualTo("Check the despatch date"));
            });
        });
    }

    @Test
    void carolIsReachableAndARepresentative() {
        Party carol = parties.findPartiesByName("Carol White").getFirst();

        assertThat(carol.addresses()).extracting(a -> a.address().address())
                .containsExactly("carol.white@acme.example", "+44 0161 4960999");
        assertThat(roles.rolesOfType("Customer service representative")).extracting(PartyRole::party)
                .extracting(id -> parties.findPartyByPartyIdentifier(id).orElseThrow().name())
                .containsExactly("Alice Smith", "Carol White");
        assertThat(parties.findPartiesByName("Alice Smith").getFirst().addresses())
                .extracting(a -> a.address().address()).contains("+44 0161 4960555");
    }
}
