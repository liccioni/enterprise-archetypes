package dev.archetypes.example.spring.crm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/**
 * A {@link dev.archetypes.crm.CustomerServiceCase}, held whole as JSON (Phase 7v part 2 plan, Decision 1). Never
 * leaves {@link JpaCustomerCommunicationManager}.
 */
@Entity
@Table(name = "customer_service_case")
public class CustomerServiceCaseEntity {

    @Id
    @Column(length = 100)
    String id;

    /** The order cases were opened in (Decision 3); set once, kept when the case changes. */
    @Column(nullable = false)
    long seq;

    /** The identifier of the role that raised the case, for {@code casesRaisedBy}. */
    @Column(nullable = false, length = 100)
    String raisedBy;

    /** {@link CrmJson} of the whole case. */
    @Lob
    @Column(nullable = false)
    String serviceCase;

    protected CustomerServiceCaseEntity() {}

    CustomerServiceCaseEntity(String id, long seq, String raisedBy) {
        this.id = id;
        this.seq = seq;
        this.raisedBy = raisedBy;
    }
}
