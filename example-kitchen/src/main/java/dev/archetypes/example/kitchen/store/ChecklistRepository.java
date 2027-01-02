package dev.archetypes.example.kitchen.store;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChecklistRepository extends JpaRepository<ChecklistEntity, String> {

    boolean existsBySiteIdAndName(String siteId, String name);

    List<ChecklistEntity> findBySiteIdOrderByName(String siteId);
}
