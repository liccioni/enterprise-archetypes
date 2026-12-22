package dev.archetypes.example.spring.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Inventory entries; used only by {@link JpaInventory}. */
interface InventoryEntryRepository extends JpaRepository<InventoryEntryEntity, String> {

    @Query("select coalesce(max(e.seq), 0) from InventoryEntryEntity e")
    long lastSeq();

    List<InventoryEntryEntity> findAllByOrderBySeq();
}
