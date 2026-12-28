package dev.archetypes.example.spring.quantity;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface UnitConversionRepository extends JpaRepository<UnitConversionEntity, UUID> {

    boolean existsBySourceAndTarget(String source, String target);
}
