package dev.archetypes.example.persistence.party;

import dev.archetypes.example.persistence.support.Columns;
import dev.archetypes.example.persistence.support.StringListConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.List;

/** The persistence shape of a {@link dev.archetypes.party.PersonName}; its lists are JSON arrays. */
@Embeddable
public class PersonNameEmbeddable {

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    List<String> prefixes;

    @Column(length = 200)
    String givenName;

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    List<String> middleNames;

    @Column(nullable = false, length = 200)
    String familyName;

    @Column(length = 200)
    String preferredName;

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    List<String> suffixes;

    @Convert(converter = StringListConverter.class)
    @Column(name = "name_uses", length = 1000)
    List<String> uses;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validFrom;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validTo;

    protected PersonNameEmbeddable() {}

    PersonNameEmbeddable(List<String> prefixes, String givenName, List<String> middleNames, String familyName,
            String preferredName, List<String> suffixes, List<String> uses, Instant validFrom, Instant validTo) {
        this.prefixes = prefixes;
        this.givenName = givenName;
        this.middleNames = middleNames;
        this.familyName = familyName;
        this.preferredName = preferredName;
        this.suffixes = suffixes;
        this.uses = uses;
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
