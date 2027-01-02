package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One check on a checklist, in its place, and the responsibility of the checklist's role type it stands for. */
@Entity
@Table(name = "kitchen_check")
public class CheckEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "checklist_id", nullable = false, length = 36)
    String checklistId;

    @Column(nullable = false)
    int position;

    @Column(nullable = false, length = 500)
    String label;

    @Column(nullable = false, length = 200)
    String responsibility;

    protected CheckEntity() {}

    public CheckEntity(String id, String checklistId, int position, String label, String responsibility) {
        this.id = id;
        this.checklistId = checklistId;
        this.position = position;
        this.label = label;
        this.responsibility = responsibility;
    }

    public String id() {
        return id;
    }

    public int position() {
        return position;
    }

    public String label() {
        return label;
    }

    public String responsibility() {
        return responsibility;
    }
}
