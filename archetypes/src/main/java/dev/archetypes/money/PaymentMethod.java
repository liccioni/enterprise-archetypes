package dev.archetypes.money;

/** How a payment is made (§11.9). */
public sealed interface PaymentMethod permits Cash, Check, PaymentCard {}
