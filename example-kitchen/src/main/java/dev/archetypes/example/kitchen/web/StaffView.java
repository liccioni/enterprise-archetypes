package dev.archetypes.example.kitchen.web;

import java.util.List;

/** Someone employed at a site, with the names of the role types they hold. */
public record StaffView(String party, String name, List<String> roles) {}
