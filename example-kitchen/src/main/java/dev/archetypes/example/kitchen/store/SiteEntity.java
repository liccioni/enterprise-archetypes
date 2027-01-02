package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A kitchen site: its own party, the business party it belongs to, and the time zone its business dates are in. */
@Entity
@Table(name = "kitchen_site")
public class SiteEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "party_id", nullable = false, length = 100)
    String partyId;

    @Column(name = "business_party_id", nullable = false, length = 100)
    String businessPartyId;

    @Column(name = "time_zone", nullable = false, length = 100)
    String timeZone;

    protected SiteEntity() {}

    public SiteEntity(String id, String partyId, String businessPartyId, String timeZone) {
        this.id = id;
        this.partyId = partyId;
        this.businessPartyId = businessPartyId;
        this.timeZone = timeZone;
    }

    public String id() {
        return id;
    }

    public String partyId() {
        return partyId;
    }

    public String businessPartyId() {
        return businessPartyId;
    }

    public String timeZone() {
        return timeZone;
    }
}
