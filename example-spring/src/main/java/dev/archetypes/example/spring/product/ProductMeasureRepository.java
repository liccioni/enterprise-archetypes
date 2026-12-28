package dev.archetypes.example.spring.product;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProductMeasureRepository extends JpaRepository<ProductMeasureEntity, String> {}
