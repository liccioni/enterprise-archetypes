package dev.archetypes.example.kitchen.web;

import tools.jackson.databind.JsonNode;

/**
 * One check's result in a run: the check, whether it passed, and why, as the library explained it (the JSON the
 * Rules page shows: {@code result} and per rule its steps) or, for a reading the run lacked, {@code missing} and
 * {@code message}.
 */
public record CheckResultView(
        String check, int position, String label, String responsibility, boolean passed, JsonNode explanation) {}
