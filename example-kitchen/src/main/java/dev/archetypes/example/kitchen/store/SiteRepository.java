package dev.archetypes.example.kitchen.store;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SiteRepository extends JpaRepository<SiteEntity, String> {

    Optional<SiteEntity> findByPartyId(String partyId);
}
