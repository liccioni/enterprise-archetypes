package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A checklist run on a business date: who recorded it and when, the readings as JSON, and the manager's sign-off once
 * given. One run per checklist per business date.
 */
@Entity
@Table(name = "kitchen_run")
public class RunEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "checklist_id", nullable = false, length = 36)
    String checklistId;

    @Column(name = "business_date", nullable = false)
    LocalDate businessDate;

    @Column(name = "recorded_by", nullable = false, length = 100)
    String recordedBy;

    @Column(name = "recorded_at", nullable = false)
    Instant recordedAt;

    @Lob
    @Column(nullable = false)
    String readings;

    @Column(name = "signed_off_by", length = 100)
    String signedOffBy;

    @Column(name = "signed_off_at")
    Instant signedOffAt;

    protected RunEntity() {}

    RunEntity(String id, String checklistId, LocalDate businessDate, String recordedBy, Instant recordedAt,
            String readings) {
        this.id = id;
        this.checklistId = checklistId;
        this.businessDate = businessDate;
        this.recordedBy = recordedBy;
        this.recordedAt = recordedAt;
        this.readings = readings;
    }
}
