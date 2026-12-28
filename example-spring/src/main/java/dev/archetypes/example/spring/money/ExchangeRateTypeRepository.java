package dev.archetypes.example.spring.money;

import org.springframework.data.jpa.repository.JpaRepository;

interface ExchangeRateTypeRepository extends JpaRepository<ExchangeRateTypeEntity, String> {}
