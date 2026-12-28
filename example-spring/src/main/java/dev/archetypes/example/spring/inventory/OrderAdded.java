package dev.archetypes.example.spring.inventory;

import dev.archetypes.order.Order;

/** Published, with the events wiring, after a new order is added (Phase 16). */
public record OrderAdded(Order order) {}
