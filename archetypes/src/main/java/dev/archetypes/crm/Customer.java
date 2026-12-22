package dev.archetypes.crm;

import dev.archetypes.party.Party;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.quantity.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A party in the role of customer, with the value the business puts on it (§6.3) and the preferences it has as a
 * customer (§4.22).
 *
 * <p>The book makes Customer a PartyRole subclass; here it wraps a role whose type is named "Customer", so the role
 * itself stays in the {@link dev.archetypes.partyrelationship.PartyRelationshipManager}. The party's general
 * preferences stay on the {@link Party}; {@link #preferencesIn(Party)} combines the two.
 *
 * @param role a role whose type is named {@value CrmRoleTypes#CUSTOMER_NAME}
 * @param customerValue the customer's value to the business, in whatever metric it uses; nullable
 * @param preferences preferences that arise in the customer role, e.g. for a product the business offers
 */
public record Customer(PartyRole role, Quantity customerValue, List<Preference> preferences) {

    public Customer {
        Objects.requireNonNull(role, "role");
        if (!CrmRoleTypes.isCustomer(role)) {
            throw new IllegalArgumentException("role must be a Customer role, not " + role.type().name());
        }
        if (preferences == null) {
            preferences = List.of();
        }
        preferences.forEach(preference -> Objects.requireNonNull(preference, "preferences"));
        preferences = List.copyOf(preferences);
    }

    /** A customer with no preferences of its own. */
    public Customer(PartyRole role, Quantity customerValue) {
        this(role, customerValue, List.of());
    }

    /**
     * The preferences in force for this customer: its own, then {@code party}'s general ones of every type it has
     * none of its own for (a type with the same name and thing), since the specific context overrides the general one (§4.22).
     *
     * @param party the party playing this customer role
     * @throws IllegalArgumentException if {@code party} isn't the one playing the role
     */
    public List<Preference> preferencesIn(Party party) {
        Objects.requireNonNull(party, "party");
        if (!party.id().equals(role.party())) {
            throw new IllegalArgumentException("§4.22 customer role " + role.id().identifier() + " is played by "
                    + role.party().identifier() + ", not " + party.id().identifier());
        }
        Set<List<Object>> ownTypes = preferences.stream().map(p -> sameTypeKey(p.type())).collect(Collectors.toSet());
        List<Preference> inForce = new ArrayList<>(preferences);
        party.preferences().stream()
                .filter(general -> !ownTypes.contains(sameTypeKey(general.type())))
                .forEach(inForce::add);
        return List.copyOf(inForce);
    }

    /** Two preference types are the same choice when they share a name and a thing, whatever their options. */
    private static List<Object> sameTypeKey(PreferenceType type) {
        return java.util.Arrays.asList(type.name(), type.thing());
    }
}
