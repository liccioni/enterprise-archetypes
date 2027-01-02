package dev.archetypes.example.kitchen.store;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AlertRepository extends JpaRepository<AlertEntity, String> {

    List<AlertEntity> findBySiteId(String siteId);

    List<AlertEntity> findByChecklistIdAndKind(String checklistId, String kind);

    Optional<AlertEntity> findByRunId(String runId);

    long countBySiteIdAndResolvedAtIsNull(String siteId);

    /**
     * Resolves the alert if no one has yet, in one conditional update, so of two racing resolutions only one changes
     * the row. It returns how many rows it changed: 0 means it was resolved already (or there's no such alert).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AlertEntity a set a.resolvedBy = :by, a.resolvedAt = :at, a.note = :note"
            + " where a.id = :id and a.resolvedAt is null")
    int resolve(String id, String by, Instant at, String note);
}
