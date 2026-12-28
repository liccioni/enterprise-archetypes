package dev.archetypes.example.spring.money;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ExchangeRateRepository extends JpaRepository<ExchangeRateEntity, UUID> {

    List<ExchangeRateEntity> findByFromCurrencyAndToCurrency(String fromCurrency, String toCurrency);
}
