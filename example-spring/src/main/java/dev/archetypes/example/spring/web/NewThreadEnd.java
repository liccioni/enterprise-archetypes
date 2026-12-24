package dev.archetypes.example.spring.web;

/** How a thread ends (§6.6): now, signed by the party that ended it, by identifier, if one is given. */
record NewThreadEnd(String terminator) {}
