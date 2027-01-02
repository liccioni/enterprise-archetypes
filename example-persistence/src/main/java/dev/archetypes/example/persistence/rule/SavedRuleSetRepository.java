package dev.archetypes.example.persistence.rule;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SavedRuleSetRepository extends JpaRepository<SavedRuleSetEntity, String> {

    Optional<SavedRuleSetEntity> findByName(String name);

    List<SavedRuleSetEntity> findAllByOrderByNameAsc();
}
