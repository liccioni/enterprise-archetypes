package dev.archetypes.party;

import java.util.List;
import java.util.Optional;

/**
 * Keeps track of the parties a business knows about (§4.23).
 *
 * <p>The book's {@code findPartyByPartyRoleIdentifier} lives in the party relationship manager instead, so this
 * package doesn't depend on role types.
 */
public interface PartyManager {

    /**
     * Records a new party.
     *
     * @throws dev.archetypes.common.RuleViolationException (§4.6) if a party with the same identifier exists
     */
    void addParty(Party party);

    /** Removes the party with this identifier; returns whether there was one. The identifier is never reused (§4.6). */
    boolean deleteParty(PartyIdentifier id);

    Optional<Party> findPartyByPartyIdentifier(PartyIdentifier id);

    /**
     * Adds an address to a stored party (§4.13) and returns the party as now stored, the address after its others.
     *
     * @throws java.util.NoSuchElementException if no party has this identifier, including a deleted one
     * @throws IllegalArgumentException if the party already has an equal address
     */
    Party addAddress(PartyIdentifier id, AddressProperties address);

    /** Every party holding this registered identifier from this authority; such identifiers aren't unique (§4.7). */
    List<Party> findPartiesByRegisteredIdentifier(String identifier, String registrationAuthority);

    /**
     * Every party known by {@code name}, ignoring case: its {@link Party#name()}, a person's given and family name
     * or preferred name, or any of its other names.
     */
    List<Party> findPartiesByName(String name);
}
