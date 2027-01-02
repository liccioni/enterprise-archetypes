package dev.archetypes.example.persistence.party;

import org.springframework.data.jpa.repository.JpaRepository;

/** Identifiers of deleted parties; used only by {@link JpaPartyManager}. */
interface RetiredPartyIdentifierRepository extends JpaRepository<RetiredPartyIdentifierEntity, String> {}
