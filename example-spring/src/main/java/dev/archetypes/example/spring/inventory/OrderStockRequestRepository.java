package dev.archetypes.example.spring.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

/** The reservation requests {@link OrderStock} has made; its own record, apart from the inventory's. */
interface OrderStockRequestRepository extends JpaRepository<OrderStockRequestEntity, String> {}
