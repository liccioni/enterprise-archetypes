package dev.archetypes.example.persistence.partyrelationship;

import org.springframework.data.jpa.repository.JpaRepository;

/** Role types by name; used only by {@link JpaPartyRelationshipManager}. */
interface PartyRoleTypeRepository extends JpaRepository<PartyRoleTypeEntity, String> {}
