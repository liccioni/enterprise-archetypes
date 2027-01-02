package dev.archetypes.example.persistence.partyrelationship;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Party roles; used only by {@link JpaPartyRelationshipManager}. */
interface PartyRoleRepository extends JpaRepository<PartyRoleEntity, String> {

    @Query("select coalesce(max(r.seq), 0) from PartyRoleEntity r")
    long lastSeq();

    List<PartyRoleEntity> findByPartyIdOrderBySeq(String partyId);

    /** The roles of the named type, in the order assigned. */
    List<PartyRoleEntity> findByTypeNameOrderBySeq(String typeName);
}
