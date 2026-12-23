package dev.archetypes.party;

import java.util.List;

/**
 * An identifiable, addressable unit that may have a legal status: a person or an organization (§4.4–4.5).
 *
 * <p>The book draws Party as an abstract class; here it is a sealed interface over two records. Two parties with
 * the same {@link #id()} are the same party, whatever their other values.
 */
public sealed interface Party permits Person, Organization {

    PartyIdentifier id();

    /** The name to show for this party. */
    String name();

    /** Free-text description; nullable. */
    String description();

    /** Identifiers issued by outside authorities; never null. */
    List<RegisteredIdentifier> registeredIdentifiers();

    /** The party's addresses and what each is used for; never null. */
    List<AddressProperties> addresses();

    /** The party's general preferences, held whatever role it plays (§4.22); never null. */
    List<Preference> preferences();

    /** A copy of this party with {@code address} after its others (§4.13); this party is unchanged. */
    Party withAddress(AddressProperties address);

    default PartyKind kind() {
        return switch (this) {
            case Person p -> PartyKind.PERSON;
            case Organization o -> PartyKind.ORGANIZATION;
        };
    }
}
