package dev.archetypes.example.kitchen.store;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckRepository extends JpaRepository<CheckEntity, String> {

    List<CheckEntity> findByChecklistIdOrderByPosition(String checklistId);
}
