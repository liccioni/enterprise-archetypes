package dev.archetypes.example.spring.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

/** The serial number high-water mark per product; used only by {@link OrderStock}. */
interface SerialNumberHighWaterRepository extends JpaRepository<SerialNumberHighWaterEntity, String> {}
