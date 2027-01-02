package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.NewRuleText;
import java.time.Instant;

/**
 * A request to track a product as a service (Phase 16b, §8.6–8.7): when it operates (both ends null: always), the
 * rule a booking must meet to be cancelled, and the name of the capacity manager bean that releases its slots; all
 * nullable.
 */
record NewServiceInventory(Instant operatesFrom, Instant operatesUntil, NewRuleText cancellation,
        String capacityManager) {}
