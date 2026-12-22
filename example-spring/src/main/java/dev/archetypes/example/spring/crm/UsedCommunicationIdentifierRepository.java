package dev.archetypes.example.spring.crm;

import org.springframework.data.jpa.repository.JpaRepository;

/** Communication identifiers ever recorded; used only by {@link JpaCustomerCommunicationManager}. */
interface UsedCommunicationIdentifierRepository extends JpaRepository<UsedCommunicationIdentifierEntity, String> {}
