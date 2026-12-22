# Phase 7t: Fuller ISO Currency and Country Catalogues Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Catalogues of every ISO 3166 country and ISO 4217 currency the running JDK knows, beyond Phase 4's
one-at-a-time factories (`IsoCountryCode.of("GB")`, `Currency.iso("GBP", "£", "p", locales)`): list and look up
countries by alpha-2 or alpha-3 code, list currency codes, and say which countries a currency is accepted in
(§11.6, each Currency is accepted in one or more Locales), so a host no longer hand-types a euro area.

**Why next:** #17 in the agreed order of extras (Batch 3); the Phase 4 plan deferred "a catalogue of ISO
currencies and countries beyond the JDK-backed factories".

**Architecture:** In `dev.archetypes.common`: a utility class `IsoCountries`. In `dev.archetypes.money`: a utility
class `IsoCurrencies` and a three-argument `Currency.iso(code, majorUnitSymbol, minorUnitSymbol)` whose locales
come from the catalogue. All data is read from `java.util.Locale` and `java.util.Currency`; nothing is typed in.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 4 plan
(`2026-12-02-phase-4-quantity-money.md`, Decisions 10–12) for Currency, Locale and IsoCountryCode. Book: ch 11
§11.5 (ISOCurrency, ISO 4217), §11.6 (Locale, ISOCountryCode, Table 11.4); ch 4 §4.10.1 (a GeographicAddress's
Locale is usually an ISOCountryCode). The book points to ISO for the data and ships none.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%, Spring 99%/98%, terminal 95%/60%).
- **Git:** branch `phase-7t-iso-catalogues`, from `main` once 7s lands. Never commit unless the user asks.
- **Nothing copied from ISO's documents.** ISO 3166 and ISO 4217 are copyrighted; the JDK's own data (from CLDR
  and the JDK's currency data file) is the only source.

## Decisions this plan makes (Claude's calls)

1. **Derive from the JDK, don't tabulate.** Countries come from
   `Locale.getISOCountries(IsoCountryCode.PART1_ALPHA2)` (each built by the existing `IsoCountryCode.of`, so
   English short name and alpha-3 code); currencies from `Currency.getAvailableCurrencies()`; which country uses
   which currency from `Currency.getInstance(Locale)`.
2. **The country numeric code and official name stay null.** The JDK has neither. Typing ~250 numeric codes in
   would copy a table and go stale on its own schedule; a host that needs them builds `IsoCountryCode` with the
   full constructor, as the Spring app's fixtures already do. Equality is by alpha-2 code, so such a country still
   equals the catalogue's.
3. **`IsoCountries`**: `all()` (sorted by alpha-2), `byAlpha2(code)` and `byAlpha3(code)` returning `Optional`.
   An unknown code is an empty result, not an error; `IsoCountryCode.of` stays the throwing lookup. Former
   countries (`PART3`) are not included: `IsoCountryCode` holds a two-letter code, which they don't have.
4. **`IsoCurrencies`**: `codes()` is every ISO 4217 code the JDK knows, historic, fund and precious-metal codes
   included; `countriesUsing(code)` is the countries whose current tender it is (sorted by alpha-2; empty for e.g.
   `DEM` or `XAU`); `currencyCodeOf(country)` is the reverse, empty where the JDK gives none (`AQ`).
5. **`Currency.iso(code, majorUnitSymbol, minorUnitSymbol)`** takes its locales from `countriesUsing`. A currency
   no country uses is IAE naming the four-argument factory, since a Currency needs at least one locale (§11.6)
   and inventing a placeholder locale would be a guess.
6. **Symbols stay the caller's.** The JDK has no minor-unit symbol, and the Phase 4 rule "no minor unit ⇒ ratio 1"
   holds, so the catalogue can't build `Currency` values on its own; it supplies codes and locales instead. No
   catalogue of ready-made `Currency` objects.
7. **Nothing is cached.** Each call reads the JDK, so a currency change with a cutover date (the JDK switches a
   country's currency on that date) is seen without a restart. The lists are small; the cost is negligible.
8. **The examples don't change.** The Spring app's hand-picked euro area keeps working; moving it onto the
   catalogue would change its locales for no gain in the story.

**JDK-version dependence and brittle tests.** The answers depend on the JDK in use and, for currencies, on the
date (e.g. this Zulu 25.0.4 already lists BG among euro users). Tests therefore assert only long-settled facts
(GB uses GBP, DE and FR use EUR, DEU is Germany, JPY has no minor unit, DEM is no country's tender, AQ has no
currency), lower bounds instead of exact counts, and consistency with the JDK itself (the alpha-2 and alpha-3
sets equal `getISOCountries`, every country's `currencyCodeOf` puts it in that currency's `countriesUsing`).

## Review Focus

1. No table of ISO data anywhere in source or tests.
2. Unknown codes: `byAlpha2`/`byAlpha3`/`currencyCodeOf` empty, `countriesUsing` empty, three-argument `iso` IAE;
   null arguments NPE naming the field.
3. `countriesUsing` and `currencyCodeOf` agree for every country.
4. Existing `IsoCountryCode.of`, four-argument `Currency.iso` and their tests unchanged.

### Task 1: IsoCountries
- [x] Failing tests (`common/IsoCountriesTest.java`) for Decisions 1–3, then implement.

### Task 2: IsoCurrencies and the three-argument Currency.iso
- [x] Failing tests (`money/IsoCurrenciesTest.java`, `money/CurrencyTest.java`) for Decisions 4–5, then implement.
      `./gradlew build` green, coverage floors met.

### Task 3: Close out
- [ ] Independent review; tick 7t on `ROADMAP.md`; ask before committing.
