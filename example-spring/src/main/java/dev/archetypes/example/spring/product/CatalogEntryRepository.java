package dev.archetypes.example.spring.product;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Catalog entry rows; used only by {@link JpaProductCatalog}. */
interface CatalogEntryRepository extends JpaRepository<CatalogEntryEntity, String> {

    @Query("select coalesce(max(e.seq), 0) from CatalogEntryEntity e")
    long lastSeq();

    /** The entries listing this product type, in the order they were added. */
    @Query("select distinct e from CatalogEntryEntity e join e.products p where p = :product order by e.seq")
    List<CatalogEntryEntity> findByProduct(@Param("product") String productTypeId);

    @Query("select distinct e from CatalogEntryEntity e join e.categories c where c = :category order by e.seq")
    List<CatalogEntryEntity> findByCategory(@Param("category") String category);
}
