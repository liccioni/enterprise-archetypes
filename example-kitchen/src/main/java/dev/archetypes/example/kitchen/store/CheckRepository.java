package dev.archetypes.example.kitchen.store;

import org.springframework.data.jpa.repository.JpaRepository;

interface CheckRepository extends JpaRepository<CheckEntity, String> {}
