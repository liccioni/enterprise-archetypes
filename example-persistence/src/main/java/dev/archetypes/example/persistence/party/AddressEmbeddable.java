package dev.archetypes.example.persistence.party;

import dev.archetypes.example.persistence.support.Columns;
import dev.archetypes.example.persistence.support.StringListConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.List;

/**
 * The persistence shape of an {@link dev.archetypes.party.AddressProperties}: the address's kind as a discriminator
 * column, the columns of every kind (only the kind's own are filled) and the uses as a JSON array.
 */
@Embeddable
public class AddressEmbeddable {

    /** Which {@link dev.archetypes.party.Address} the row holds. */
    enum Kind {
        GEOGRAPHIC,
        TELECOM,
        EMAIL,
        WEB_PAGE
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    Kind kind;

    /** The address's uses, sorted, as a JSON array. */
    @Convert(converter = StringListConverter.class)
    @Column(name = "address_uses", nullable = false, length = 1000)
    List<String> uses;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validFrom;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validTo;

    // GEOGRAPHIC

    @Convert(converter = StringListConverter.class)
    @Column(length = 2000)
    List<String> addressLines;

    @Column(length = 200)
    String city;

    @Column(length = 200)
    String regionOrState;

    @Column(length = 50)
    String zipOrPostCode;

    @Column(length = 2)
    String countryAlpha2Code;

    @Column(length = 200)
    String countryShortName;

    @Column(length = 3)
    String countryAlpha3Code;

    @Column(length = 3)
    String countryNumericCode;

    @Column(length = 500)
    String countryOfficialName;

    @Column(length = 2000)
    String countryDescription;

    // TELECOM

    @Column(length = 10)
    String countryCode;

    @Column(length = 10)
    String nationalDirectDialingPrefix;

    @Column(length = 20)
    String areaCode;

    @Column(length = 50)
    String number;

    @Column(length = 20)
    String extension;

    @Column(length = 100)
    String physicalType;

    // EMAIL

    @Column(length = 500)
    String emailAddress;

    // WEB_PAGE

    @Column(length = 2000)
    String url;

    protected AddressEmbeddable() {}

    AddressEmbeddable(Kind kind, List<String> uses, Instant validFrom, Instant validTo) {
        this.kind = kind;
        this.uses = uses;
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
