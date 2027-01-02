package dev.archetypes.example.persistence.web;

import java.time.Instant;

/**
 * An optional responsibility to give a role (§5.8): its name, when it applies (open-ended when absent), and who signs
 * the assignment and why (both optional, but a reason needs a signer).
 */
record NewResponsibilityAssignment(String name, Instant validFrom, Instant validTo, String signedBy, String reason) {}
