package dev.archetypes.party;

import dev.archetypes.common.RuleViolationException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A {@link PartyManager} held in memory, keeping parties in the order they were added.
 *
 * <p>A deleted party's identifier is retired and never accepted again, so nothing that still refers to it (a role,
 * a signature) can end up pointing at a different party. Not thread-safe.
 */
public final class InMemoryPartyManager implements PartyManager {

    private final Map<PartyIdentifier, Party> parties = new LinkedHashMap<>();
    private final Set<PartyIdentifier> retired = new HashSet<>();

    @Override
    public void addParty(Party party) {
        Objects.requireNonNull(party, "party");
        if (parties.containsKey(party.id())) {
            throw new RuleViolationException("§4.6", "a party with identifier " + party.id().identifier()
                    + " already exists");
        }
        if (retired.contains(party.id())) {
            throw new RuleViolationException("§4.6", "identifier " + party.id().identifier()
                    + " belonged to a deleted party and can't be reused");
        }
        parties.put(party.id(), party);
    }

    @Override
    public boolean deleteParty(PartyIdentifier id) {
        Objects.requireNonNull(id, "id");
        boolean removed = parties.remove(id) != null;
        if (removed) {
            retired.add(id);
        }
        return removed;
    }

    @Override
    public Party addAddress(PartyIdentifier id, AddressProperties address) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(address, "address");
        Party party = parties.get(id);
        if (party == null) {
            throw new NoSuchElementException("no party " + id.identifier());
        }
        if (party.addresses().contains(address)) {
            throw new IllegalArgumentException("party " + id.identifier() + " already has this address");
        }
        Party updated = party.withAddress(address);
        parties.put(id, updated);
        return updated;
    }

    @Override
    public Optional<Party> findPartyByPartyIdentifier(PartyIdentifier id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(parties.get(id));
    }

    @Override
    public List<Party> findPartiesByRegisteredIdentifier(String identifier, String registrationAuthority) {
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(registrationAuthority, "registrationAuthority");
        return parties.values().stream()
                .filter(party -> party.registeredIdentifiers().stream()
                        .anyMatch(r -> r.identifier().equals(identifier)
                                && r.registrationAuthority().equals(registrationAuthority)))
                .toList();
    }

    @Override
    public List<Party> findPartiesByName(String name) {
        Objects.requireNonNull(name, "name");
        return parties.values().stream()
                .filter(party -> namesOf(party).anyMatch(candidate -> candidate.equalsIgnoreCase(name)))
                .toList();
    }

    /** The display name, the legal name and every other name the party is known by. */
    private static Stream<String> namesOf(Party party) {
        Stream<String> legalAndOther = switch (party) {
            case Person p -> Stream.concat(Stream.of(p.personName()), p.otherPersonNames().stream())
                    .flatMap(n -> Stream.of(fullName(n), n.preferredName()));
            case Organization o -> Stream.concat(Stream.of(o.organizationName()), o.otherOrganizationNames().stream())
                    .map(OrganizationName::name);
        };
        return Stream.concat(Stream.of(party.name()), legalAndOther).filter(Objects::nonNull);
    }

    private static String fullName(PersonName name) {
        return name.givenName() == null ? name.familyName() : name.givenName() + " " + name.familyName();
    }
}
