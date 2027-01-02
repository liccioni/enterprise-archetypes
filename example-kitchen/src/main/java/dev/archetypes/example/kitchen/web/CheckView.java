package dev.archetypes.example.kitchen.web;

import tools.jackson.databind.JsonNode;

/**
 * One check: its place, label and the responsibility it stands for, with that responsibility's conditions of
 * satisfaction as the rule JSON the Rules page shows ({@code RuleSetJson}).
 */
public record CheckView(String id, int position, String label, String responsibility, JsonNode rule) {}
