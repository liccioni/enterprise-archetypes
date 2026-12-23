package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PersonTest {

    private static final PartyIdentifier ID = new PartyIdentifier("alice");

    @Test
    @DisplayName("§4.11 a person's name is their preferred name, else given and family name")
    void nameUsesPreferredNameFirst() {
        assertThat(Person.of(ID, PersonName.of("Alice", "Smith")).name()).isEqualTo("Alice Smith");
        assertThat(Person.of(ID, PersonName.of(null, "Smith")).name()).isEqualTo("Smith");

        PersonName withPreferred = new PersonName(List.of(), "Alice", List.of(), "Smith", "Ali", List.of(),
                List.of(), ValidityPeriod.ALWAYS);
        assertThat(Person.of(ID, withPreferred).name()).isEqualTo("Ali");
    }

    @Test
    @DisplayName("§4.11 a person has exactly one gender value")
    void requiresGender() {
        assertThatThrownBy(() -> new Person(ID, PersonName.of("Alice", "Smith"), List.of(), null, null, null,
                        List.of(), List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("gender");
        assertThat(Person.of(ID, PersonName.of("Alice", "Smith")).gender()).isEqualTo(IsoGender.NOT_KNOWN);
    }

    @Test
    @DisplayName("§4.15 a person has one current legal name")
    void requiresIdAndName() {
        assertThatThrownBy(() -> Person.of(ID, null)).isInstanceOf(NullPointerException.class).hasMessage("personName");
        assertThatThrownBy(() -> Person.of(null, PersonName.of("Alice", "Smith")))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id");
    }

    @Test
    @DisplayName("§4.6 two versions of a party with the same identifier are the same party")
    void equalityIsByIdentifier() {
        Person a = Person.of(ID, PersonName.of("Alice", "Smith"));
        Person b = Person.of(ID, PersonName.of("Alice", "Jones"));

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(new HashSet<>(List.of(a, b))).hasSize(1);
        assertThat(a).isNotEqualTo(Person.of(new PartyIdentifier("bob"), PersonName.of("Alice", "Smith")));
    }

    @Test
    @DisplayName("§4.5 a party's lists can't be changed from outside")
    void listsAreCopiedAndUnmodifiable() {
        AddressProperties home = new AddressProperties(new EmailAddress("alice@example.com"), Set.of("home"));
        List<AddressProperties> addresses = new ArrayList<>(List.of(home));
        Person alice = new Person(ID, PersonName.of("Alice", "Smith"), List.of(), IsoGender.FEMALE, null, null,
                List.of(), addresses);

        addresses.add(new AddressProperties(new EmailAddress("other@example.com"), Set.of("work")));

        assertThat(alice.addresses()).containsExactly(home);
        assertThatThrownBy(() -> alice.addresses().add(home)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullListsMeanEmpty() {
        Person alice = new Person(ID, PersonName.of("Alice", "Smith"), null, IsoGender.FEMALE, null, null, null,
                null);
        assertThat(alice.otherPersonNames()).isEmpty();
        assertThat(alice.registeredIdentifiers()).isEmpty();
        assertThat(alice.addresses()).isEmpty();
    }

    @Test
    void kindIsPerson() {
        Party party = Person.of(ID, PersonName.of("Alice", "Smith"));
        assertThat(party.kind()).isEqualTo(PartyKind.PERSON);
    }

    @Test
    void nullListElementsAreRejectedNamingTheField() {
        List<AddressProperties> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new Person(ID, PersonName.of("Alice", "Smith"), List.of(), IsoGender.FEMALE, null,
                        null, List.of(), withNull))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("addresses");
    }

    @Test
    @DisplayName("§4.22 a person holds their general preferences, which don't change who they are")
    void generalPreferences() {
        Preference vegetarian = new Preference(PreferenceTest.MEAL, PreferenceTest.VEGETARIAN);
        List<Preference> preferences = new ArrayList<>(List.of(vegetarian));
        Person alice = new Person(ID, PersonName.of("Alice", "Smith"), List.of(), IsoGender.FEMALE, null, null,
                List.of(), List.of(), preferences);
        preferences.clear();

        Party party = alice;
        assertThat(party.preferences()).containsExactly(vegetarian);
        assertThat(alice).isEqualTo(Person.of(ID, PersonName.of("Alice", "Smith")));
        assertThat(Person.of(ID, PersonName.of("Alice", "Smith")).preferences()).isEmpty();
        assertThat(new Person(ID, PersonName.of("Alice", "Smith"), List.of(), IsoGender.FEMALE, null, null,
                List.of(), List.of(), null).preferences()).isEmpty();
        List<Preference> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new Person(ID, PersonName.of("Alice", "Smith"), List.of(), IsoGender.FEMALE, null,
                        null, List.of(), List.of(), withNull))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("preferences");
    }

    @Test
    @DisplayName("§4.13 withAddress appends an address and keeps everything else")
    void withAddressAppendsAndKeepsTheRest() {
        AddressProperties home = new AddressProperties(new EmailAddress("bob@home.example"), Set.of("home"));
        AddressProperties work = new AddressProperties(new EmailAddress("bob@work.example"), Set.of("work"));
        Person bob = new Person(new PartyIdentifier("bob"), PersonName.of("Bob", "Jones"), List.of(), IsoGender.MALE,
                null, "a customer", List.of(), List.of(home), List.of());

        Person moved = (Person) bob.withAddress(work);

        assertThat(moved.addresses()).containsExactly(home, work);
        assertThat(moved).isEqualTo(new Person(bob.id(), bob.personName(), bob.otherPersonNames(), bob.gender(),
                bob.dateOfBirth(), bob.description(), bob.registeredIdentifiers(), List.of(home, work),
                bob.preferences()));
        assertThat(bob.addresses()).containsExactly(home);
        assertThatThrownBy(() -> bob.withAddress(null)).isInstanceOf(NullPointerException.class).hasMessage("address");
    }
}
