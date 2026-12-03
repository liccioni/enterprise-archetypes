package dev.archetypes.example.spring.order;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The persistence shape of a {@link dev.archetypes.partyrelationship.PartySummary} playing a role in an order. */
@Embeddable
public class PartySummaryEmbeddable {

    /** The party's identifier, if known; what {@code findOrders(party, role)} queries. */
    @Column(length = 100)
    String partyIdentifier;

    @Column(length = 100)
    String roleIdentifier;

    @Column(nullable = false, length = 500)
    String name;

    @Column(nullable = false, length = 2000)
    String address;

    @Column(length = 50)
    String telephoneNumber;

    @Column(length = 500)
    String emailAddress;

    protected PartySummaryEmbeddable() {}

    PartySummaryEmbeddable(String partyIdentifier, String roleIdentifier, String name, String address,
            String telephoneNumber, String emailAddress) {
        this.partyIdentifier = partyIdentifier;
        this.roleIdentifier = roleIdentifier;
        this.name = name;
        this.address = address;
        this.telephoneNumber = telephoneNumber;
        this.emailAddress = emailAddress;
    }
}
