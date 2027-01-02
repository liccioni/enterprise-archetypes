package dev.archetypes.example.kitchen.web;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One run's reading of a variable, on the run's business date. */
public record ReadingPoint(LocalDate date, BigDecimal value) {}
