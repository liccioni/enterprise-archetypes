package dev.archetypes.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.IsoGender;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CustomerPreferencesTest {

    static final PreferenceOption VEGETARIAN = new PreferenceOption("vegetarian", null);
    static final PreferenceOption VEGAN = new PreferenceOption("vegan", null);
    static final PreferenceType DIET = new PreferenceType("diet", null, List.of(VEGETARIAN, VEGAN), null);
    static final PreferenceOption EMAIL = new PreferenceOption("email", null);
    static final PreferenceOption POST = new PreferenceOption("post", null);
    static final PreferenceType CONTACT = new PreferenceType("contact by", null, List.of(EMAIL, POST), null);
    static final PreferenceOption AISLE = new PreferenceOption("aisle", null);
    static final PreferenceType SEAT = new PreferenceType("seat", null, List.of(AISLE), null);

    private final Person bob = new Person(new PartyIdentifier("bob"), PersonName.of("Bob", "Jones"), List.of(),
            IsoGender.MALE, null, null, List.of(), List.of(),
            List.of(new Preference(DIET, VEGETARIAN), new Preference(CONTACT, POST)));
    private final PartyRole bobAsCustomer =
            new PartyRole(new PartyRoleIdentifier("bob-customer"), bob.id(), CrmRoleTypes.CUSTOMER);

    @Test
    @DisplayName("§4.22 a customer holds the preferences it has in that role; none by default")
    void roleSpecificPreferences() {
        Preference byEmail = new Preference(CONTACT, EMAIL);
        List<Preference> preferences = new ArrayList<>(List.of(byEmail));
        Customer customer = new Customer(bobAsCustomer, null, preferences);
        preferences.clear();

        assertThat(customer.preferences()).containsExactly(byEmail);
        assertThat(new Customer(bobAsCustomer, null).preferences()).isEmpty();
        assertThat(new Customer(bobAsCustomer, null, null).preferences()).isEmpty();
        List<Preference> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new Customer(bobAsCustomer, null, withNull))
                .isInstanceOf(NullPointerException.class).hasMessage("preferences");
    }

    @Test
    @DisplayName("§4.22 a customer's own preferences override the party's general ones of the same type")
    void specificOverridesGeneral() {
        Preference byEmail = new Preference(CONTACT, EMAIL);
        Preference aisle = new Preference(SEAT, AISLE);
        Customer customer = new Customer(bobAsCustomer, null, List.of(byEmail, aisle));

        assertThat(customer.preferencesIn(bob))
                .containsExactly(byEmail, aisle, new Preference(DIET, VEGETARIAN));
    }

    @Test
    @DisplayName("§4.22 a customer with no preferences of its own has the party's general ones")
    void generalOnly() {
        assertThat(new Customer(bobAsCustomer, null).preferencesIn(bob))
                .containsExactly(new Preference(DIET, VEGETARIAN), new Preference(CONTACT, POST));
    }

    @Test
    @DisplayName("§4.22 a customer's preferences are read with the party playing the role")
    void sameParty() {
        Customer customer = new Customer(bobAsCustomer, null);
        Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

        assertThatThrownBy(() -> customer.preferencesIn(alice))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§4.22")
                .hasMessageContaining("alice");
        assertThatThrownBy(() -> customer.preferencesIn(null))
                .isInstanceOf(NullPointerException.class).hasMessage("party");
    }

    @Test
    @DisplayName("§4.22 a customer's preference overrides a general one whose type has the same name and thing")
    void sameTypeByNameAndThing() {
        PreferenceOption sms = new PreferenceOption("sms", null);
        PreferenceType contactWithSms = new PreferenceType("contact by", "how to reach the customer",
                List.of(EMAIL, sms), null);
        Preference bySms = new Preference(contactWithSms, sms);
        Customer customer = new Customer(bobAsCustomer, null, List.of(bySms));

        assertThat(customer.preferencesIn(bob)).containsExactly(bySms, new Preference(DIET, VEGETARIAN));

        PreferenceType contactAboutWidgets = new PreferenceType("contact by", null, List.of(EMAIL, POST),
                new dev.archetypes.product.ProductIdentifier("WIDGET"));
        Preference aboutWidgets = new Preference(contactAboutWidgets, EMAIL);
        assertThat(new Customer(bobAsCustomer, null, List.of(aboutWidgets)).preferencesIn(bob))
                .containsExactly(aboutWidgets, new Preference(DIET, VEGETARIAN), new Preference(CONTACT, POST));
    }
}
