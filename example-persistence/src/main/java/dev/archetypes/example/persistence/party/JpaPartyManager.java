package dev.archetypes.example.persistence.party;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * A {@link PartyManager} backed by JPA. It behaves as {@code InMemoryPartyManager} does (Decision 6): the same
 * exceptions for the same misuse, parties listed in the order they were added, and a deleted party's identifier
 * retired for good. *
 * <p>Known gaps against the in-memory manager: name matching runs in SQL, so it can differ from Java's
 * {@code equalsIgnoreCase} for a few Unicode names (final sigma, dotted capital I, ß); and insertion order comes from a
 * {@code seq} column read and incremented without locking, so like the in-memory manager it assumes one writer.
 */
@Component
@Transactional
public class JpaPartyManager implements PartyManager {

    private final PartyRepository parties;
    private final RetiredPartyIdentifierRepository retired;

    JpaPartyManager(PartyRepository parties, RetiredPartyIdentifierRepository retired) {
        this.parties = parties;
        this.retired = retired;
    }

    @Override
    public void addParty(Party party) {
        Objects.requireNonNull(party, "party");
        String id = party.id().identifier();
        if (parties.existsById(id)) {
            throw new RuleViolationException("§4.6", "a party with identifier " + id + " already exists");
        }
        if (retired.existsById(id)) {
            throw new RuleViolationException("§4.6", "identifier " + id
                    + " belonged to a deleted party and can't be reused");
        }
        PartyEntity entity = PartyMapper.toEntity(party);
        entity.seq = parties.lastSeq() + 1;
        parties.save(entity);
    }

    @Override
    public Party addAddress(PartyIdentifier id, AddressProperties address) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(address, "address");
        PartyEntity entity = parties.findById(id.identifier())
                .orElseThrow(() -> new NoSuchElementException("no party " + id.identifier()));
        Party party = PartyMapper.toParty(entity);
        if (party.addresses().contains(address)) {
            throw new IllegalArgumentException("party " + id.identifier() + " already has this address");
        }
        entity.addresses.add(PartyMapper.toEmbeddable(address));
        return party.withAddress(address);
    }

    @Override
    public boolean deleteParty(PartyIdentifier id) {
        Objects.requireNonNull(id, "id");
        Optional<PartyEntity> stored = parties.findById(id.identifier());
        stored.ifPresent(entity -> {
            parties.delete(entity);
            retired.save(new RetiredPartyIdentifierEntity(entity.id));
        });
        return stored.isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Party> findPartyByPartyIdentifier(PartyIdentifier id) {
        Objects.requireNonNull(id, "id");
        return parties.findById(id.identifier()).map(PartyMapper::toParty);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Party> findPartiesByRegisteredIdentifier(String identifier, String registrationAuthority) {
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(registrationAuthority, "registrationAuthority");
        return parties.findByRegisteredIdentifier(identifier, registrationAuthority).stream()
                .map(PartyMapper::toParty)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Party> findPartiesByName(String name) {
        Objects.requireNonNull(name, "name");
        return parties.findByKnownName(PartyMapper.lowerCase(name)).stream().map(PartyMapper::toParty).toList();
    }

    /** Every party, sorted by name ignoring case, then in the order they were added. */
    @Transactional(readOnly = true)
    public List<Party> allParties() {
        return parties.findAll().stream()
                .sorted(Comparator.comparingLong((PartyEntity entity) -> entity.seq))
                .map(PartyMapper::toParty)
                .sorted(Comparator.comparing(Party::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
