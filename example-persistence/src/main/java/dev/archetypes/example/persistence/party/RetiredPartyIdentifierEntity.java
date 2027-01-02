package dev.archetypes.example.persistence.party;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The identifier of a deleted party, kept so it is never given to another party (§4.6). */
@Entity
@Table(name = "retired_party_identifier")
public class RetiredPartyIdentifierEntity {

    @Id
    @Column(length = 100)
    String id;

    protected RetiredPartyIdentifierEntity() {}

    RetiredPartyIdentifierEntity(String id) {
        this.id = id;
    }
}
