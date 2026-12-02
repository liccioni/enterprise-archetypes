package dev.archetypes.money;

/** The account behind a credit or debit card (§11.9.3). */
public sealed interface CardAccount permits CreditAccount, DebitAccount {}
