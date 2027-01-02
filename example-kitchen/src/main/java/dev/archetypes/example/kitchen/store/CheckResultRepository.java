package dev.archetypes.example.kitchen.store;

import org.springframework.data.jpa.repository.JpaRepository;

interface CheckResultRepository extends JpaRepository<CheckResultEntity, String> {}
