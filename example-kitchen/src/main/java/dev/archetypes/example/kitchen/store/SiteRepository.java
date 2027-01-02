package dev.archetypes.example.kitchen.store;

import org.springframework.data.jpa.repository.JpaRepository;

interface SiteRepository extends JpaRepository<SiteEntity, String> {}
