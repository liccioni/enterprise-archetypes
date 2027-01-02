package dev.archetypes.example.kitchen.store;

import org.springframework.data.jpa.repository.JpaRepository;

interface ChecklistRepository extends JpaRepository<ChecklistEntity, String> {}
