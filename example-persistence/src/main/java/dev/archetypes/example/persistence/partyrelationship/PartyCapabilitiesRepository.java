package dev.archetypes.example.persistence.partyrelationship;

import org.springframework.data.jpa.repository.JpaRepository;

/** Party capabilities, keyed by party identifier; used only by {@link JpaPartyRelationshipManager}. */
interface PartyCapabilitiesRepository extends JpaRepository<PartyCapabilitiesEntity, String> {}
