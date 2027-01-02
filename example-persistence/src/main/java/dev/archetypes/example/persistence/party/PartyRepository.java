package dev.archetypes.example.persistence.party;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Party rows; used only by {@link JpaPartyManager}. */
interface PartyRepository extends JpaRepository<PartyEntity, String> {

    @Query("select coalesce(max(p.seq), 0) from PartyEntity p")
    long lastSeq();

    /** Parties known by {@code name}, which must already be lower-cased, in the order they were added. */
    @Query("select distinct p from PartyEntity p join p.knownNames n where n = :name order by p.seq")
    List<PartyEntity> findByKnownName(@Param("name") String name);

    @Query("""
            select distinct p from PartyEntity p join p.registeredIdentifiers r
            where r.identifier = :identifier and r.registrationAuthority = :authority
            order by p.seq""")
    List<PartyEntity> findByRegisteredIdentifier(
            @Param("identifier") String identifier, @Param("authority") String registrationAuthority);
}
