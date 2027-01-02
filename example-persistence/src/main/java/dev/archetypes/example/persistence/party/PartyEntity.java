package dev.archetypes.example.persistence.party;

import dev.archetypes.party.IsoGender;
import dev.archetypes.party.PartyKind;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The persistence shape of a {@link dev.archetypes.party.Party}: one row per party, keyed by its identifier
 * (Decision 4), with its names, registered identifiers and addresses in element collections (Decision 3).
 *
 * <p>Mutable and JPA-annotated as JPA needs; it never leaves {@link JpaPartyManager}.
 */
@Entity
@Table(name = "party")
public class PartyEntity {

    @Id
    @Column(length = 100)
    String id;

    /** The order parties were added in, so finders list them as the in-memory manager does. */
    @Column(nullable = false)
    long seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    PartyKind kind;

    @Column(length = 2000)
    String description;

    /** {@link PreferenceJson} of the party's general preferences (§4.22); {@code null} if it has none. */
    @Lob
    String preferences;

    /** A person's; {@code null} for an organization. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    IsoGender gender;

    LocalDate dateOfBirth;

    /** A person's names: the current name first, then the others in order. Empty for an organization. */
    @ElementCollection
    @CollectionTable(name = "party_person_name", joinColumns = @JoinColumn(name = "party_id"))
    @OrderColumn(name = "list_index")
    List<PersonNameEmbeddable> personNames = new ArrayList<>();

    /** An organization's names: the current name first, then the others in order. Empty for a person. */
    @ElementCollection
    @CollectionTable(name = "party_organization_name", joinColumns = @JoinColumn(name = "party_id"))
    @OrderColumn(name = "list_index")
    List<OrganizationNameEmbeddable> organizationNames = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "party_registered_identifier", joinColumns = @JoinColumn(name = "party_id"))
    @OrderColumn(name = "list_index")
    List<RegisteredIdentifierEmbeddable> registeredIdentifiers = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "party_address", joinColumns = @JoinColumn(name = "party_id"))
    @OrderColumn(name = "list_index")
    List<AddressEmbeddable> addresses = new ArrayList<>();

    /**
     * Every name the party is known by, lower-cased: derived on save so {@code findPartiesByName} runs in SQL. Never
     * read back into the party.
     */
    @ElementCollection
    @CollectionTable(name = "party_known_name", joinColumns = @JoinColumn(name = "party_id"))
    @Column(name = "name", length = 500)
    Set<String> knownNames = new HashSet<>();

    protected PartyEntity() {}

    PartyEntity(String id, PartyKind kind) {
        this.id = id;
        this.kind = kind;
    }
}
