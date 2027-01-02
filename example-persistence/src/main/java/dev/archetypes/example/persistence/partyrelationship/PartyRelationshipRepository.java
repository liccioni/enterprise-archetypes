package dev.archetypes.example.persistence.partyrelationship;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Party relationships; used only by {@link JpaPartyRelationshipManager}. */
interface PartyRelationshipRepository extends JpaRepository<PartyRelationshipEntity, Long> {

    @Query("select coalesce(max(r.seq), 0) from PartyRelationshipEntity r")
    long lastSeq();

    /** The relationships {@code role} is in, on either side, in the order formed. */
    @Query("""
            select r from PartyRelationshipEntity r
            where r.clientRoleId = :role or r.supplierRoleId = :role
            order by r.seq""")
    List<PartyRelationshipEntity> findInvolving(@Param("role") String role);

    boolean existsByClientRoleIdAndSupplierRoleIdAndTypeName(
            String clientRoleId, String supplierRoleId, String typeName);
}
