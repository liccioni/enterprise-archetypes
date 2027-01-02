package dev.archetypes.example.spring.inventory;

import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Instances in stock; used only by {@link JpaInventory}. Every list is in stock order: arrival, then seq. */
interface StockRepository extends JpaRepository<StockedInstanceEntity, String> {

    @Query("select coalesce(max(s.seq), 0) from StockedInstanceEntity s")
    long lastSeq();

    boolean existsByProductId(String productId);

    List<StockedInstanceEntity> findByProductIdOrderByArrivedAscSeqAsc(String productId);

    List<StockedInstanceEntity> findByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(String productId);

    /**
     * The same, locked for update until the transaction ends (#138): a request claiming instances takes turns with
     * the others for the product, and re-reads what is free once it has the lock, so no two reservations claim one.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<StockedInstanceEntity> findForUpdateByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(String productId);

    List<StockedInstanceEntity> findByReservedByOrderByArrivedAscSeqAsc(String reservedBy);

    int countByProductIdAndReservedByIsNull(String productId);

    int countByProductIdAndReservedByIsNotNull(String productId);
}
