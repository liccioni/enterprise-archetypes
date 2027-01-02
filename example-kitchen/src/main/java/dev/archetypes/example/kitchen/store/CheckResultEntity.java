package dev.archetypes.example.kitchen.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/** One check's result in a run: whether it passed, and the library's explanation of why, as JSON. */
@Entity
@Table(name = "kitchen_check_result")
public class CheckResultEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "run_id", nullable = false, length = 36)
    String runId;

    @Column(name = "check_id", nullable = false, length = 36)
    String checkId;

    @Column(nullable = false)
    boolean passed;

    @Lob
    @Column(nullable = false)
    String explanation;

    protected CheckResultEntity() {}

    public CheckResultEntity(String id, String runId, String checkId, boolean passed, String explanation) {
        this.id = id;
        this.runId = runId;
        this.checkId = checkId;
        this.passed = passed;
        this.explanation = explanation;
    }

    public String checkId() {
        return checkId;
    }

    public boolean passed() {
        return passed;
    }

    /** The JSON {@code RuleEvaluation} writes, or what a missing reading left: {@code missing} and {@code message}. */
    public String explanation() {
        return explanation;
    }
}
