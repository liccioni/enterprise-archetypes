package dev.archetypes.example.spring.web;

/** A request to add {@code count} new instances to a product's stock (Phase 16). */
record NewStock(int count) {}
