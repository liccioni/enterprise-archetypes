package dev.archetypes.example.persistence.party;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.RegisteredIdentifier;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** The cases of the library's {@code InMemoryPartyManagerTest}, against the database, plus round trips. */
@DataJpaTest
@Import(JpaPartyManager.class)
class JpaPartyManagerTest {

    private static final RegisteredIdentifier VAT =
            new RegisteredIdentifier("GB123456789", "VAT", "HMRC", ValidityPeriod.ALWAYS);

    @Autowired
    PartyManager parties;

    @Autowired
    JpaPartyManager jpaParties;

    @Autowired
    TestEntityManager entityManager;

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    /** Writes everything to the database and forgets it, so the next read comes from the tables. */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void allPartiesAreSortedByName() {
        parties.addParty(Organization.of(new PartyIdentifier("bob"), OrganizationName.of("bob")));
        parties.addParty(acme);
        parties.addParty(Organization.of(new PartyIdentifier("carol"), OrganizationName.of("carol")));
        flushAndClear();

        assertThat(jpaParties.allParties()).extracting(Party::name).containsExactly("Acme Ltd", "bob", "carol");
    }

    @Test
    void everyFieldSurvivesTheDatabase() {
        List<Party> all = List.of(PartyFixtures.fullPerson(), PartyFixtures.sparsePerson(),
                PartyFixtures.fullOrganization(), PartyFixtures.sparseOrganization());
        all.forEach(parties::addParty);
        flushAndClear();

        for (Party party : all) {
            Party back = parties.findPartyByPartyIdentifier(party.id()).orElseThrow();
            assertThat(back).isEqualTo(party);
            assertSameFields(back, party);
        }
    }

    @Test
    @DisplayName("§4.23 a party added can be found by its identifier")
    void addThenFind() {
        parties.addParty(acme);
        flushAndClear();

        assertThat(parties.findPartyByPartyIdentifier(acme.id())).contains(acme);
        assertThat(parties.findPartyByPartyIdentifier(alice.id())).isEmpty();
    }

    @Test
    @DisplayName("§4.23 a party can be deleted")
    void deleteReturnsWhetherAnythingWasRemoved() {
        parties.addParty(acme);
        flushAndClear();

        assertThat(parties.deleteParty(acme.id())).isTrue();
        flushAndClear();
        assertThat(parties.deleteParty(acme.id())).isFalse();
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).isEmpty();
    }

    @Test
    @DisplayName("§4.6 a party identifier is unique")
    void rejectsASecondPartyWithTheSameIdentifier() {
        parties.addParty(acme);
        flushAndClear();
        Organization renamed = Organization.of(acme.id(), OrganizationName.of("Acme Holdings"));

        assertThatThrownBy(() -> parties.addParty(renamed))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§4.6"));
        flushAndClear();
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().name()).isEqualTo("Acme Ltd");
    }

    @Test
    @DisplayName("§4.6 the same identifier can't be reused across kinds of party")
    void rejectsAPersonWithAnOrganizationsIdentifier() {
        parties.addParty(acme);
        flushAndClear();

        assertThatThrownBy(() -> parties.addParty(Person.of(acme.id(), PersonName.of(null, "Acme"))))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§4.6"));
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).containsInstanceOf(Organization.class);
    }

    @Test
    @DisplayName("§4.6 a deleted party's identifier is never reused")
    void rejectsReusingADeletedIdentifier() {
        parties.addParty(alice);
        parties.deleteParty(alice.id());
        flushAndClear();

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
        flushAndClear();

        assertThat(parties.findPartiesByName("ali")).containsExactly(ali);
        assertThat(parties.findPartiesByName("Alice Smith")).containsExactly(ali);
        assertThat(parties.findPartiesByName("alice jones")).containsExactly(ali);
        assertThat(parties.findPartiesByName("Widgets Direct")).containsExactly(trading);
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
        flushAndClear();

        assertThat(parties.findPartiesByRegisteredIdentifier("GB123456789", "HMRC"))
                .containsExactly(acmeUk, acmeGroup);
        assertThat(parties.findPartiesByRegisteredIdentifier("GB123456789", "IRS")).isEmpty();
    }

    @Test
    void findByNameIgnoresCase() {
        parties.addParty(acme);
        parties.addParty(alice);
        flushAndClear();

        assertThat(parties.findPartiesByName("acme ltd")).containsExactly(acme);
        assertThat(parties.findPartiesByName("ALICE SMITH")).containsExactly(alice);
        assertThat(parties.findPartiesByName("Acme")).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> parties.addParty(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> parties.findPartyByPartyIdentifier(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void addsAnAddressThatSurvivesAReload() {
        AddressProperties first = PartyFixtures.everyAddressKind().getFirst();
        AddressProperties email = new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"));
        parties.addParty(acme.withAddress(first));
        flushAndClear();

        Party returned = parties.addAddress(acme.id(), email);
        flushAndClear();

        Party reloaded = parties.findPartyByPartyIdentifier(acme.id()).orElseThrow();
        assertThat(reloaded.addresses()).containsExactly(first, email);
        assertSameFields(reloaded, returned);
    }

    @Test
    void refusesAnAddressForAnUnknownOrDeletedParty() {
        AddressProperties email = new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"));
        assertThatThrownBy(() -> parties.addAddress(new PartyIdentifier("nobody"), email))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no party nobody");
        parties.addParty(acme);
        parties.deleteParty(acme.id());
        flushAndClear();

        assertThatThrownBy(() -> parties.addAddress(acme.id(), email))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no party acme");
    }

    @Test
    void refusesAnAddressThePartyAlreadyHasAfterAReload() {
        AddressProperties email = new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"));
        parties.addParty(acme);
        parties.addAddress(acme.id(), email);
        flushAndClear();

        assertThatThrownBy(() -> parties.addAddress(acme.id(), email))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("party acme already has this address");
        flushAndClear();
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().addresses()).containsExactly(email);
    }
}
