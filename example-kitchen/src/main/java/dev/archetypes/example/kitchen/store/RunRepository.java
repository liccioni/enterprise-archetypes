package dev.archetypes.example.kitchen.store;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RunRepository extends JpaRepository<RunEntity, String> {

    List<RunEntity> findByChecklistIdOrderByBusinessDateDesc(String checklistId);

    /**
     * Signs the run off if no one has yet, in one conditional update, so of two racing sign-offs only one changes
     * the row. It returns how many rows it changed: 0 means it was signed off already (or there's no such run).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RunEntity r set r.signedOffBy = :by, r.signedOffAt = :at where r.id = :id and r.signedOffBy is null")
    int signOff(String id, String by, Instant at);
}
