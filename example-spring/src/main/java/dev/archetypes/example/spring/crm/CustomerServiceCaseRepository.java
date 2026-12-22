package dev.archetypes.example.spring.crm;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Customer service cases; used only by {@link JpaCustomerCommunicationManager}. */
interface CustomerServiceCaseRepository extends JpaRepository<CustomerServiceCaseEntity, String> {

    @Query("select coalesce(max(c.seq), 0) from CustomerServiceCaseEntity c")
    long lastSeq();

    /** The cases this role raised, in the order opened. */
    List<CustomerServiceCaseEntity> findByRaisedByOrderBySeq(String raisedBy);
}
