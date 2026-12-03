package dev.archetypes.example.spring.order;

import dev.archetypes.order.PartySummaryRoleInOrder;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Order rows; used only by {@link JpaOrderManager}. Every finder lists orders in the order they were added. */
interface OrderRepository extends JpaRepository<OrderEntity, String> {

    @Query("select coalesce(max(o.seq), 0) from OrderEntity o")
    long lastSeq();

    /** Orders where {@code party} plays {@code role}, one of the roles held in the parties map. */
    @Query("""
            select o from OrderEntity o join o.parties p
            where key(p) = :role and p.partyIdentifier = :party
            order by o.seq""")
    List<OrderEntity> findByPartyInRole(
            @Param("party") String partyIdentifier, @Param("role") PartySummaryRoleInOrder role);

    @Query("select o from OrderEntity o where o.orderReceiver.partyIdentifier = :party order by o.seq")
    List<OrderEntity> findByOrderReceiver(@Param("party") String partyIdentifier);

    @Query("""
            select distinct o from OrderEntity o join o.lines l
            where l.receiver.partyIdentifier = :party
            order by o.seq""")
    List<OrderEntity> findByLineReceiver(@Param("party") String partyIdentifier);

    List<OrderEntity> findAllByOrderBySeq();

    List<OrderEntity> findByDateCreatedGreaterThanEqualOrderBySeq(Instant from);

    List<OrderEntity> findByDateCreatedLessThanOrderBySeq(Instant to);

    List<OrderEntity> findByDateCreatedGreaterThanEqualAndDateCreatedLessThanOrderBySeq(Instant from, Instant to);
}
