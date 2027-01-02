package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/**
 * An alert on a checklist for a business date, of one kind (such as a missed window or a failed check), with the run
 * that raised it if any, and who resolved it, when and why once resolved. One per checklist, date and kind.
 */
@Entity
@Table(name = "kitchen_alert")
public class AlertEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "site_id", nullable = false, length = 36)
    String siteId;

    @Column(nullable = false, length = 20)
    String kind;

    @Column(name = "checklist_id", nullable = false, length = 36)
    String checklistId;

    @Column(name = "business_date", nullable = false)
    LocalDate businessDate;

    @Column(name = "run_id", length = 36)
    String runId;

    @Column(name = "raised_at", nullable = false)
    Instant raisedAt;

    @Column(name = "resolved_at")
    Instant resolvedAt;

    @Column(name = "resolved_by", length = 100)
    String resolvedBy;

    @Column(length = 2000)
    String note;

    protected AlertEntity() {}

    public AlertEntity(String id, String siteId, String kind, String checklistId, LocalDate businessDate,
            String runId, Instant raisedAt, String note) {
        this.id = id;
        this.siteId = siteId;
        this.kind = kind;
        this.checklistId = checklistId;
        this.businessDate = businessDate;
        this.runId = runId;
        this.raisedAt = raisedAt;
        this.note = note;
    }

    public String id() {
        return id;
    }

    public String siteId() {
        return siteId;
    }

    public String kind() {
        return kind;
    }

    public String checklistId() {
        return checklistId;
    }

    public LocalDate businessDate() {
        return businessDate;
    }

    /** The run that raised it (a failed check), or null for a missed window. */
    public String runId() {
        return runId;
    }

    public Instant raisedAt() {
        return raisedAt;
    }

    /** When it was resolved, or null while it's open. */
    public Instant resolvedAt() {
        return resolvedAt;
    }

    public String resolvedBy() {
        return resolvedBy;
    }

    /** What the alert says when raised, and once resolved, the resolver's note instead. */
    public String note() {
        return note;
    }
}
