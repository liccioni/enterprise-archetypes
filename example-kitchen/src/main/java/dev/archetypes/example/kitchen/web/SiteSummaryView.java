package dev.archetypes.example.kitchen.web;

/** A site as the list of sites shows it: its organization and business, by id and name, and its time zone. */
public record SiteSummaryView(
        String id, String party, String name, String business, String businessName, String timeZone) {}
