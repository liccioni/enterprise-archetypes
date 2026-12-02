package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.InMemoryPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CrmRolesTest {

    private final Person bob = Person.of(new PartyIdentifier("bob"), PersonName.of("Bob", "Jones"));
    private final Person carol = Person.of(new PartyIdentifier("carol"), PersonName.of("Carol", "White"));
    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));

    private final PartyManager parties = new InMemoryPartyManager();
    private final PartyRelationshipManager roles = new InMemoryPartyRelationshipManager(parties);

    @BeforeEach
    void registerParties() {
        parties.addParty(bob);
        parties.addParty(carol);
        parties.addParty(acme);
    }

    @Test
    @DisplayName("§6.3 a customer is a role a party plays, not a kind of party")
    void customerIsARole() {
        PartyRole personCustomer = roles.assignRole(bob.id(), CrmRoleTypes.CUSTOMER);
        PartyRole organizationCustomer = roles.assignRole(acme.id(), CrmRoleTypes.CUSTOMER);

        Customer valued = new Customer(personCustomer, new Quantity(new BigDecimal("1200"), Units.ONE));
        Customer unvalued = new Customer(organizationCustomer, null);

        assertThat(valued.role().party()).isEqualTo(bob.id());
        assertThat(valued.customerValue()).isEqualTo(new Quantity(new BigDecimal("1200"), Units.ONE));
        assertThat(unvalued.customerValue()).isNull();
        assertThat(unvalued.role().party()).isEqualTo(acme.id());
    }

    @Test
    @DisplayName("§6.6 only a person can be a customer service representative")
    void onlyAPersonCanBeARepresentative() {
        assertThat(roles.assignRole(carol.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE).party())
                .isEqualTo(carol.id());
        assertThatThrownBy(() -> roles.assignRole(acme.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§5.7"));
    }

    @Test
    @DisplayName("§6.3 the customer wrapper needs a customer role")
    void customerWrapperNeedsACustomerRole() {
        PartyRole representative = roles.assignRole(carol.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE);

        assertThatThrownBy(() -> new Customer(representative, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Customer(null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("role");
    }

    @Test
    @DisplayName("§6.6 a customer agent represents another role")
    void customerAgentRepresentsAnotherRole() {
        PartyRole customer = roles.assignRole(bob.id(), CrmRoleTypes.CUSTOMER);
        PartyRole agentRole = roles.assignRole(acme.id(), CrmRoleTypes.CUSTOMER_AGENT);
        PartyRole representative = roles.assignRole(carol.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE);

        CustomerAgent agent = new CustomerAgent(agentRole, customer.id());

        assertThat(agent.represents()).isEqualTo(customer.id());
        assertThatThrownBy(() -> new CustomerAgent(agentRole, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("represents");
        assertThatThrownBy(() -> new CustomerAgent(agentRole, agentRole.id()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerAgent(representative, customer.id()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§6.3 CRM roles are recognised by their type's name, so a host may define its own")
    void rolesAreRecognisedByName() {
        PartyRoleType hostCustomer = new PartyRoleType("Customer", "a host's own customer type",
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRole role = new PartyRole(PartyRoleIdentifier.random(), bob.id(), hostCustomer);
        PartyRole agent = new PartyRole(PartyRoleIdentifier.random(), acme.id(), CrmRoleTypes.CUSTOMER_AGENT);
        PartyRole representative =
                new PartyRole(PartyRoleIdentifier.random(), carol.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE);

        assertThat(CrmRoleTypes.isCustomer(role)).isTrue();
        assertThat(CrmRoleTypes.isCustomerAgent(role)).isFalse();
        assertThat(CrmRoleTypes.isCustomerAgent(agent)).isTrue();
        assertThat(CrmRoleTypes.isRepresentative(representative)).isTrue();
        assertThat(CrmRoleTypes.isRepresentative(agent)).isFalse();
        assertThat(new Customer(role, null).role()).isEqualTo(role);
    }

    @Test
    @DisplayName("§6.6 customers and customer agents may be persons or organizations; representatives only persons")
    void roleTypeConstraints() {
        assertThat(CrmRoleTypes.CUSTOMER.canPlayRole(bob)).isTrue();
        assertThat(CrmRoleTypes.CUSTOMER.canPlayRole(acme)).isTrue();
        assertThat(CrmRoleTypes.CUSTOMER_AGENT.canPlayRole(bob)).isTrue();
        assertThat(CrmRoleTypes.CUSTOMER_AGENT.canPlayRole(acme)).isTrue();
        assertThat(CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE.canPlayRole(carol)).isTrue();
        assertThat(CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE.canPlayRole(acme)).isFalse();
    }
}
