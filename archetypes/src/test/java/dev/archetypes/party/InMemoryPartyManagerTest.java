package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InMemoryPartyManagerTest {

    private static final RegisteredIdentifier VAT =
            new RegisteredIdentifier("GB123456789", "VAT", "HMRC", ValidityPeriod.ALWAYS);

    private final PartyManager parties = new InMemoryPartyManager();
    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    @Test
    @DisplayName("§4.23 a party added can be found by its identifier")
    void addThenFind() {
        parties.addParty(acme);

        assertThat(parties.findPartyByPartyIdentifier(acme.id())).contains(acme);
        assertThat(parties.findPartyByPartyIdentifier(alice.id())).isEmpty();
    }

    @Test
    @DisplayName("§4.23 a party can be deleted")
    void deleteReturnsWhetherAnythingWasRemoved() {
        parties.addParty(acme);

        assertThat(parties.deleteParty(acme.id())).isTrue();
        assertThat(parties.deleteParty(acme.id())).isFalse();
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).isEmpty();
    }

    @Test
    @DisplayName("§4.6 a party identifier is unique")
    void rejectsASecondPartyWithTheSameIdentifier() {
        parties.addParty(acme);
        Organization renamed = Organization.of(acme.id(), OrganizationName.of("Acme Holdings"));

        assertThatThrownBy(() -> parties.addParty(renamed))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§4.6"));
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().name()).isEqualTo("Acme Ltd");
    }

    @Test
    @DisplayName("§4.6 the same identifier can't be reused across kinds of party")
    void rejectsAPersonWithAnOrganizationsIdentifier() {
        parties.addParty(acme);

        assertThatThrownBy(() -> parties.addParty(Person.of(acme.id(), PersonName.of(null, "Acme"))))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§4.6"));
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).containsInstanceOf(Organization.class);
    }

    @Test
    @DisplayName("§4.6 a deleted party's identifier is never reused")
    void rejectsReusingADeletedIdentifier() {
        parties.addParty(alice);
        parties.deleteParty(alice.id());

        assertThatThrownBy(() -> parties.addParty(Organization.of(alice.id(), OrganizationName.of("Alice Ltd"))))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§4.6"));
        assertThat(parties.findPartyByPartyIdentifier(alice.id())).isEmpty();
    }

    @Test
    @DisplayName("§4.15 a person is found by their legal name as well as their preferred name")
    void findByNameSearchesLegalAndOtherNames() {
        Person ali = new Person(new PartyIdentifier("ali"), new PersonName(List.of(), "Alice", List.of(), "Smith",
                "Ali", List.of(), List.of(), ValidityPeriod.ALWAYS), List.of(PersonName.of("Alice", "Jones")),
                IsoGender.FEMALE, null, null, List.of(), List.of());
        Organization trading = new Organization(new PartyIdentifier("acme-trading"), OrganizationName.of("Acme Ltd"),
                List.of(OrganizationName.of("Widgets Direct")), null, List.of(), List.of());
        parties.addParty(ali);
        parties.addParty(trading);

        assertThat(parties.findPartiesByName("ali")).containsExactly(ali);
        assertThat(parties.findPartiesByName("Alice Smith")).containsExactly(ali);
        assertThat(parties.findPartiesByName("alice jones")).containsExactly(ali);
        assertThat(parties.findPartiesByName("Widgets Direct")).containsExactly(trading);
    }

    @Test
    @DisplayName("§4.15 a person with no given name is found by their family name as well as their preferred name")
    void findByFamilyNameAlone() {
        Person prince = Person.of(new PartyIdentifier("prince"), new PersonName(List.of(), null, List.of(), "Nelson",
                "Prince", List.of(), List.of(), ValidityPeriod.ALWAYS));
        parties.addParty(prince);

        assertThat(prince.name()).isEqualTo("Prince");
        assertThat(parties.findPartiesByName("nelson")).containsExactly(prince);
    }

    @Test
    @DisplayName("§4.7 registered identifiers may be shared")
    void findsEveryPartyWithARegisteredIdentifier() {
        Organization acmeUk = new Organization(new PartyIdentifier("acme-uk"), OrganizationName.of("Acme UK"),
                List.of(), null, List.of(VAT), List.of());
        Organization acmeGroup = new Organization(new PartyIdentifier("acme-group"),
                OrganizationName.of("Acme Group"), List.of(), null, List.of(VAT), List.of());
        parties.addParty(acmeUk);
        parties.addParty(acmeGroup);
        parties.addParty(alice);

        assertThat(parties.findPartiesByRegisteredIdentifier("GB123456789", "HMRC"))
                .containsExactly(acmeUk, acmeGroup);
        assertThat(parties.findPartiesByRegisteredIdentifier("GB123456789", "IRS")).isEmpty();
        assertThat(parties.findPartiesByRegisteredIdentifier("GB987654321", "HMRC")).isEmpty();
    }

    @Test
    void findByNameIgnoresCase() {
        parties.addParty(acme);
        parties.addParty(alice);

        assertThat(parties.findPartiesByName("acme ltd")).containsExactly(acme);
        assertThat(parties.findPartiesByName("ALICE SMITH")).containsExactly(alice);
        assertThat(parties.findPartiesByName("Acme")).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> parties.addParty(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> parties.findPartyByPartyIdentifier(null)).isInstanceOf(NullPointerException.class);
    }

    private static final AddressProperties ACME_EMAIL =
            new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"));

    @Test
    @DisplayName("§4.13 an address can be added to a stored party")
    void addsAnAddressToAStoredParty() {
        parties.addParty(acme);

        Party updated = parties.addAddress(acme.id(), ACME_EMAIL);

        assertThat(updated.addresses()).containsExactly(ACME_EMAIL);
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).contains(updated);
    }

    @Test
    void refusesAnAddressForAnUnknownParty() {
        assertThatThrownBy(() -> parties.addAddress(new PartyIdentifier("nobody"), ACME_EMAIL))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no party nobody");
    }

    @Test
    void refusesAnAddressForADeletedParty() {
        parties.addParty(acme);
        parties.deleteParty(acme.id());

        assertThatThrownBy(() -> parties.addAddress(acme.id(), ACME_EMAIL))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no party acme");
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).isEmpty();
    }

    @Test
    void refusesAnAddressThePartyAlreadyHas() {
        parties.addParty(acme);
        parties.addAddress(acme.id(), ACME_EMAIL);

        assertThatThrownBy(() -> parties.addAddress(acme.id(), ACME_EMAIL))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("party acme already has this address");
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().addresses()).containsExactly(ACME_EMAIL);
    }

    @Test
    void refusesANullAddressOrIdentifier() {
        parties.addParty(acme);

        assertThatThrownBy(() -> parties.addAddress(acme.id(), null))
                .isInstanceOf(NullPointerException.class).hasMessage("address");
        assertThatThrownBy(() -> parties.addAddress(null, ACME_EMAIL))
                .isInstanceOf(NullPointerException.class).hasMessage("id");
    }
}
