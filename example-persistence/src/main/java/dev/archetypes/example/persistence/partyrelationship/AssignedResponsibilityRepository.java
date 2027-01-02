package dev.archetypes.example.persistence.partyrelationship;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Responsibilities given to roles; used only by {@link JpaPartyRelationshipManager}. */
interface AssignedResponsibilityRepository extends JpaRepository<AssignedResponsibilityEntity, Long> {

    @Query("select coalesce(max(a.seq), 0) from AssignedResponsibilityEntity a")
    long lastSeq();

    List<AssignedResponsibilityEntity> findByRoleIdOrderBySeq(String roleId);

    boolean existsByRoleIdAndName(String roleId, String name);
}
