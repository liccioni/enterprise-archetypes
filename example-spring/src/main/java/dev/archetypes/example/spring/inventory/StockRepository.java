package dev.archetypes.example.spring.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Instances in stock; used only by {@link JpaInventory}. Every list is in stock order: arrival, then seq. */
interface StockRepository extends JpaRepository<StockedInstanceEntity, String> {

    @Query("select coalesce(max(s.seq), 0) from StockedInstanceEntity s")
    long lastSeq();

    boolean existsByProductId(String productId);

    List<StockedInstanceEntity> findByProductIdOrderByArrivedAscSeqAsc(String productId);

    List<StockedInstanceEntity> findByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(String productId);

    List<StockedInstanceEntity> findByReservedByOrderByArrivedAscSeqAsc(String reservedBy);

    int countByProductIdAndReservedByIsNull(String productId);

    int countByProductIdAndReservedByIsNotNull(String productId);
}
