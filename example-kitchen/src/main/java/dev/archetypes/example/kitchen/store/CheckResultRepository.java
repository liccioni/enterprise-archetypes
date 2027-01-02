package dev.archetypes.example.kitchen.store;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckResultRepository extends JpaRepository<CheckResultEntity, String> {

    List<CheckResultEntity> findByRunId(String runId);
}
