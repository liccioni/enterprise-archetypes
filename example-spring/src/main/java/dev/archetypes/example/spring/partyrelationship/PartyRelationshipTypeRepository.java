package dev.archetypes.example.spring.partyrelationship;

import org.springframework.data.jpa.repository.JpaRepository;

/** Relationship types by name; used only by {@link JpaPartyRelationshipManager}. */
interface PartyRelationshipTypeRepository extends JpaRepository<PartyRelationshipTypeEntity, String> {}
