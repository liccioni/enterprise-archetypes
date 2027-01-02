package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.NewRuleText;
import tools.jackson.databind.JsonNode;

/**
 * A request to start tracking a product's stock (Phase 16, §8.4–8.5): optional rules as text for who may reserve,
 * when a reservation may be cancelled and when the stock needs restocking, and the facts the restock rule weighs.
 */
record NewInventory(
        NewRuleText availability, NewRuleText cancellation, NewRuleText restock, JsonNode restockContext) {}
