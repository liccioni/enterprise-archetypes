package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;

/** A site's checklist: the window it must be run in each business day, and the role type whose staff run it. */
@Entity
@Table(name = "kitchen_checklist")
public class ChecklistEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "site_id", nullable = false, length = 36)
    String siteId;

    @Column(nullable = false, length = 200)
    String name;

    @Column(name = "window_start", nullable = false)
    LocalTime windowStart;

    @Column(name = "window_end", nullable = false)
    LocalTime windowEnd;

    @Column(name = "role_type", nullable = false, length = 200)
    String roleType;

    @Column(name = "created_on", nullable = false)
    LocalDate createdOn;

    protected ChecklistEntity() {}

    public ChecklistEntity(String id, String siteId, String name, LocalTime windowStart, LocalTime windowEnd, String roleType,
            LocalDate createdOn) {
        this.id = id;
        this.siteId = siteId;
        this.name = name;
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
        this.roleType = roleType;
        this.createdOn = createdOn;
    }

    public String id() {
        return id;
    }

    public String siteId() {
        return siteId;
    }

    public String name() {
        return name;
    }

    public LocalTime windowStart() {
        return windowStart;
    }

    public LocalTime windowEnd() {
        return windowEnd;
    }

    public String roleType() {
        return roleType;
    }

    public LocalDate createdOn() {
        return createdOn;
    }
}
