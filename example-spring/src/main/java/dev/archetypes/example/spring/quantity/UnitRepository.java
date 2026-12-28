package dev.archetypes.example.spring.quantity;

import org.springframework.data.jpa.repository.JpaRepository;

interface UnitRepository extends JpaRepository<UnitEntity, String> {

    boolean existsByName(String name);
}
