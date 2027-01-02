package dev.archetypes.example.kitchen.store;

import org.springframework.data.jpa.repository.JpaRepository;

interface AlertRepository extends JpaRepository<AlertEntity, String> {}
