package dev.archetypes.example.spring.product;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Product type rows; used only by {@link JpaProductCatalog}. */
interface ProductTypeRepository extends JpaRepository<ProductTypeEntity, String> {

    @Query("select coalesce(max(t.seq), 0) from ProductTypeEntity t")
    long lastSeq();

    List<ProductTypeEntity> findByNameIgnoreCaseOrderBySeq(String name);

    List<ProductTypeEntity> findAllByOrderBySeq();
}
