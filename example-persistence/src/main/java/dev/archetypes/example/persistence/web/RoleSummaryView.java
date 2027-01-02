package dev.archetypes.example.persistence.web;

/** A role in a list: its type, and the party playing it by identifier and name. */
record RoleSummaryView(String id, String type, String partyId, String partyName) {}
