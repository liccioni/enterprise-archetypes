package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * The persistence shape of an {@link dev.archetypes.partyrelationship.AssignedResponsibility} (§5.8). The
 * responsibility itself is read back from the role's type by {@link #name}.
 */
@Entity
@Table(name = "assigned_responsibility")
public class AssignedResponsibilityEntity {

    /** The order responsibilities were given in. */
    @Id
    Long seq;

    @Column(name = "role_id", nullable = false, length = 100)
    String roleId;

    @Column(nullable = false, length = 200)
    String name;

    @Column(nullable = false)
    boolean mandatory;

    @Column(name = "valid_from")
    Instant validFrom;

    @Column(name = "valid_to")
    Instant validTo;

    /** The signature as JSON, or {@code null} if nobody signed. */
    @Lob
    @Column(name = "assigned_by")
    String assignedBy;

    protected AssignedResponsibilityEntity() {}

    AssignedResponsibilityEntity(long seq, String roleId, String name, boolean mandatory, Instant validFrom,
            Instant validTo, String assignedBy) {
        this.seq = seq;
        this.roleId = roleId;
        this.name = name;
        this.mandatory = mandatory;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.assignedBy = assignedBy;
    }
}
