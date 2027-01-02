package dev.archetypes.example.persistence.party;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** The persistence shape of a {@link dev.archetypes.party.RegisteredIdentifier}. */
@Embeddable
public class RegisteredIdentifierEmbeddable {

    @Column(nullable = false, length = 200)
    String identifier;

    @Column(name = "identifier_type", length = 100)
    String type;

    @Column(nullable = false, length = 200)
    String registrationAuthority;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validFrom;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validTo;

    protected RegisteredIdentifierEmbeddable() {}

    RegisteredIdentifierEmbeddable(
            String identifier, String type, String registrationAuthority, Instant validFrom, Instant validTo) {
        this.identifier = identifier;
        this.type = type;
        this.registrationAuthority = registrationAuthority;
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
