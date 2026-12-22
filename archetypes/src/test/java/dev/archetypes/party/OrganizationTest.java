package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrganizationTest {

    private static final PartyIdentifier ID = new PartyIdentifier("acme");

    @Test
    @DisplayName("§4.16 an organization's name is its organization name")
    void nameIsOrganizationName() {
        assertThat(Organization.of(ID, OrganizationName.of("Acme Ltd")).name()).isEqualTo("Acme Ltd");
    }

    @Test
    void requiresIdAndName() {
        assertThatThrownBy(() -> Organization.of(ID, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("organizationName");
        assertThatThrownBy(() -> Organization.of(null, OrganizationName.of("Acme Ltd")))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id");
    }

    @Test
    @DisplayName("§4.6 two versions of a party with the same identifier are the same party")
    void equalityIsByIdentifier() {
        Organization a = Organization.of(ID, OrganizationName.of("Acme Ltd"));
        Organization b = Organization.of(ID, OrganizationName.of("Acme Holdings"));

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(new HashSet<>(List.of(a, b))).hasSize(1);
        assertThat(a).isNotEqualTo(Organization.of(new PartyIdentifier("acme-2"), OrganizationName.of("Acme Ltd")));
    }

    @Test
    void aPersonAndAnOrganizationAreNeverEqual() {
        Party org = Organization.of(ID, OrganizationName.of("Acme Ltd"));
        Party person = Person.of(ID, PersonName.of(null, "Acme"));
        assertThat(org).isNotEqualTo(person);
        assertThat(person).isNotEqualTo(org);
    }

    @Test
    @DisplayName("§4.5 a party's lists can't be changed from outside")
    void listsAreCopied() {
        List<OrganizationName> otherNames = new ArrayList<>(List.of(OrganizationName.of("Acme")));
        Organization acme = new Organization(ID, OrganizationName.of("Acme Ltd"), otherNames, null, List.of(),
                List.of());

        otherNames.clear();

        assertThat(acme.otherOrganizationNames()).containsExactly(OrganizationName.of("Acme"));
    }

    @Test
    @DisplayName("§4.5 a party's lists may be left null, meaning none")
    void nullListsAreEmpty() {
        Organization acme = new Organization(ID, OrganizationName.of("Acme Ltd"), null, null, null, null);

        assertThat(acme.otherOrganizationNames()).isEmpty();
        assertThat(acme.registeredIdentifiers()).isEmpty();
        assertThat(acme.addresses()).isEmpty();
    }

    @Test
    void kindIsOrganization() {
        Party party = Organization.of(ID, OrganizationName.of("Acme Ltd"));
        assertThat(party.kind()).isEqualTo(PartyKind.ORGANIZATION);
    }

    @Test
    @DisplayName("§4.22 an organization holds its general preferences too")
    void generalPreferences() {
        Preference vegan = new Preference(PreferenceTest.MEAL, PreferenceTest.VEGAN);
        Organization acme = new Organization(ID, OrganizationName.of("Acme Ltd"), List.of(), null, List.of(),
                List.of(), List.of(vegan));

        assertThat(acme.preferences()).containsExactly(vegan);
        assertThat(Organization.of(ID, OrganizationName.of("Acme Ltd")).preferences()).isEmpty();
        assertThat(new Organization(ID, OrganizationName.of("Acme Ltd"), List.of(), null, List.of(), List.of(), null)
                .preferences()).isEmpty();
    }
}
