package dev.archetypes.example.kitchen.store;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChecklistRepository extends JpaRepository<ChecklistEntity, String> {

    List<ChecklistEntity> findBySiteIdOrderByName(String siteId);
}
