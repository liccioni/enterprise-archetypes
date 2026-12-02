# Phase 4: Quantity and Money Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The cores of Quantity (ch 10) and Money (ch 11) in new `dev.archetypes.quantity` and `dev.archetypes.money`
packages: metrics and units, quantities with exact arithmetic, comparison and the book's seven rounding strategies,
unit conversion, currencies, money, exchange rates. The book's Locale and ISOCountryCode replace the Phase 2
`Country` stand-in, and the terminal story gains a costed step.

**Architecture:** Immutable records over `BigDecimal`. A sealed `Unit` family (base units held as data, derived
units in a canonical form) is the metric of a `Quantity`; `Money` is its own record over a `Currency`, offering
only the operations the book allows for money (Table 11.5). Rounding is a value (`RoundingPolicy`) applied to an
amount, shared by both.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1 modelling, §5.2 core vs extras, §5.3 tests).
Book source: chapters 10 and 11, read from `~/.cache/enterprise-archetypes/book/html/ch10.html` and `ch11.html`.
Almost everything is in images: `graphics/10fig01.gif`–`10fig08.gif`, `10tab02.jpg`–`10tab08b.jpg` (operations,
RoundingPolicy, the rounding examples), `11fig01.gif`–`11fig06.gif`, `11tab02.jpg`–`11tab06.jpg`.

## Core and extras (spec §5.2)

- **Core, Quantity (ch 10):** Metric, Unit, SystemOfUnits, the seven SI base units and ManHour (§10.5–10.9),
  DerivedUnit and DerivedUnitTerm (§10.8), Quantity's arithmetic, comparison and rounding (§10.10),
  RoundingPolicy and RoundingStrategy, StandardConversion and UnitConverter (§10.11).
- **Core, Money (ch 11):** Money and its operations (§11.4, §11.7), Currency with ISO and non-ISO kinds (§11.5),
  Locale and ISOCountryCode (§11.6), ExchangeRate and CurrencyConverter (§11.8).
- **Extras, later:** ExchangeRateType and its applicability rules (§11.8.1, optional in the diagram); dividing
  money by a non-monetary quantity for a cost per unit (Table 11.5, see Decision 8); a catalogue of ISO currencies
  and countries beyond the JDK-backed factories.
- **Moved to Phase 5:** Payment and PaymentMethod (§11.9). A payment is between parties and goes with Order (ch 9);
  putting it in `money` now would make `money` depend on `party` while `party` depends on the Locale family.

## Global Constraints

Everything in the Phase 1–2 plan's Global Constraints still applies (immutability, `List.copyOf`, nullable optional
components documented as such, `Preconditions.requireNonBlank`, NPE naming the field / IAE for malformed values,
`RuleViolationException` with a `§` section for cross-object book rules, display names citing sections and never
quoting the book, a one-line comment where the Java shape departs from the UML). In addition:

- New packages `dev.archetypes.quantity` (may depend on `common`) and `dev.archetypes.money` (may depend on
  `common` and `quantity`). Neither may depend on `party`, `partyrelationship` or `rule`.
- Amounts are `BigDecimal`. Never `double`, not even in tests. Division uses `MathContext.DECIMAL128`.
- The library has no JPMS module, so a sealed type's permitted subtypes must share its package.
- Unit definitions are short descriptions in our own words, not the BIPM definitions printed in Table 10.3.
- **Git:** branch `phase-4-quantity-money` (off `main` at `de4a8b9`). **Never commit** unless the user asks in that
  moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls on book ambiguities)

1. **Units are data.** One `BaseUnit` record covers the book's SIBaseUnit subclasses and ManHour; `Units` holds the
   seven SI units (system `SystemOfUnits.SI`, "SI"/"BIPM") and `MAN_HOUR` (no symbol, no system, §10.9) as
   constants. Host apps add units such as "each" the same way (spec §5.1).
2. **Derived units are canonical.** A term is a `BaseUnit` and a non-zero power (the book allows any Unit; flattening
   keeps one representation). Building a unit merges terms on the same base unit, drops zero powers, and sorts by
   unit name, so `m × m` is `m^2` and `(m·s) ÷ s` is plain `m` again, which keeps `add` working on the result. If
   every term cancels the result is `Units.ONE`, a dimensionless base unit that never appears as a term.
3. **Metric is a plain interface**, not sealed: `Currency` lives in another package (Global Constraints).
4. **Money is its own record**, not a subtype of Quantity: records can't extend, and money supports only part of
   Quantity's operations (Table 11.5). It shares `RoundingPolicy` and the comparison names.
5. **Amounts compare by value.** `Quantity` and `Money` override `equals`/`hashCode` so `1.0 m` equals `1.00 m`
   (equal amount by `compareTo`, equal metric; hash on `stripTrailingZeros()`). This departs from spec §5.1's
   "pure values keep field-by-field equality" because `BigDecimal.equals` counts scale, which would make the
   book's `equalTo` and Java's `equals` disagree.
6. **Mismatched metrics are IAE** (`add`, `subtract`, comparisons, `exchange`), message starting with the section,
   e.g. `"§10.10.1 ..."`. It is a type error between two values, as in Phase 3, not a manager-level rule.
7. **Division** uses `MathContext.DECIMAL128` (34 significant digits), the "very high precision" §10.10.3 asks for;
   callers round when they present a result. Dividing by zero throws Java's `ArithmeticException`.
8. **Money ÷ non-monetary Quantity is deferred.** The book allows it ("euros per kilo") but its result mixes a
   currency into a derived unit, which DerivedUnitTerm (units only) can't hold. Revisit with Product pricing (ch 7).
   Money × Quantity and Money ÷ Money are simply absent (Table 11.5: not meaningful).
9. **Rounding results keep a non-negative scale**: rounding 142.312 to −1 digits gives `140`, not `1.4E+2`. ROUND
   compares the first discarded digit (ignoring sign) with `roundingDigit` (0–9); with 5 it is half-up.
10. **Currency identity is its alphabetic code** (§11.5): `equals`/`hashCode` use it alone. ISO vs non-ISO is a
    `boolean iso` component instead of two subclasses; an ISO currency needs a three-letter upper-case code and, if
    given, a three-digit numeric code. Introduction and expiration dates become one `ValidityPeriod`. With no minor
    unit symbol, the minor-to-major ratio must be 1 (Table 11.2).
11. **Locale lives in `common`**, not `money`, because party addresses use it and Phase 5's Payment will make
    `money` depend on `party`. `Locale` is sealed over `IsoCountryCode` and `GeneralLocale` (for things like a
    loyalty programme, the book's LoyaltyProgramCode example). Equality is by `identifier()`.
12. **JDK-backed factories:** `IsoCountryCode.of("GB")` and `Currency.iso("GBP", "£", "p", locales)` fill names,
    codes and the minor-unit ratio from `java.util.Locale` / `java.util.Currency` (English display names), so tests
    and hosts don't hand-type ISO tables.
13. **Unit conversion is exact-match only** (§10.11): a conversion from the quantity's unit to the target, amount ×
    factor. No inverse, no chaining; a converter refuses two conversions for the same pair. Converting to the same
    unit returns the quantity unchanged.
14. **CurrencyConverter is a manager** (interface + in-memory, spec §5.1). Rates for the same currency pair may not
    have overlapping validity, since with no ExchangeRateType (an extra) there'd be no way to choose between them.
    `exchange` takes the rate explicitly, as in the book, and returns the unrounded amount.

## Review Focus

1. **Amounts at different scales** (`10` vs `10.00` EUR) → equal, same hash, `equalTo` true. Pinned in Tasks 4 and 6.
2. **Non-terminating division** (1 m ÷ 3) → a 34-digit result, never `ArithmeticException`; ÷ 0 → `ArithmeticException`.
   Pinned in Task 4.
3. **Mixing metrics** (m + s, GBP + EUR, comparing kg with m, exchanging GBP with a EUR→USD rate) → IAE, never a
   silent result. Pinned in Tasks 4, 6 and 7.
4. **Negative amounts and negative `numberOfDigits` in rounding** → the book's −4.45 examples and 142.312 → 140 / 100.
   Pinned in Task 3.
5. **Units that cancel** (m ÷ m, m·s ÷ s) → `ONE` and `m`, and the result can be added to a plain metre quantity.
   Pinned in Tasks 2 and 4.

---

### Task 1: Locale and ISOCountryCode replace the Country stand-in

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/common/{Locale,IsoCountryCode,GeneralLocale}.java`
- Delete: `archetypes/src/main/java/dev/archetypes/common/Country.java`, `archetypes/src/test/java/dev/archetypes/common/CountryTest.java`
- Modify: `archetypes/src/main/java/dev/archetypes/party/GeographicAddress.java` (component `IsoCountryCode country`,
  drop the stand-in javadoc), `archetypes/src/test/java/dev/archetypes/party/AddressTest.java`,
  `example-terminal/src/main/java/dev/archetypes/example/terminal/Story.java` (`IsoCountryCode.of("GB")`)
- Test: `archetypes/src/test/java/dev/archetypes/common/LocaleTest.java`

**Interfaces:**
- Produces:
  - `sealed interface Locale permits IsoCountryCode, GeneralLocale { String identifier(); String name(); String description(); }` (description nullable; §11.6)
  - `record IsoCountryCode(String alpha2Code, String shortName, String alpha3Code, String numericCode, String officialName, String description) implements Locale`;
    `identifier()` = `alpha2Code`, `name()` = `shortName`; last four nullable; `IsoCountryCode(String alpha2Code, String shortName)`;
    `static IsoCountryCode of(String alpha2Code)`
  - `record GeneralLocale(String identifier, String name, String description) implements Locale`
  - Both override `equals`/`hashCode` on `identifier()` (Decision 11)

- [ ] **Step 1: Write the failing tests** (`LocaleTest`)
  - `"§11.6 an ISO country code is two upper-case letters"`: `"gb"`, `"GBR"` → IAE; null → NPE `"alpha2Code"`; blank short name → IAE
  - `"§11.6 optional ISO codes are checked when given"`: alpha3 `"GB"` → IAE; numeric `"8"` → IAE; numeric `"008"` accepted (a string, leading zeros kept)
  - `"§11.6 a country's identifier is its alpha-2 code and its name the short name"`
  - `"§11.6 of() reads the JDK"`: `IsoCountryCode.of("DE")` has short name `"Germany"`, alpha3 `"DEU"`; `of("ZZ")` → IAE
  - `"§11.6 locales are equal by identifier"`: `of("GB")` equals `new IsoCountryCode("GB", "UK")`, same hash
  - `"§11.6 a general locale names a context such as a loyalty programme"`: `new GeneralLocale("AA", "AAdvantage", null)`; blank identifier → IAE
- [ ] **Step 2:** Replace `Country` with `IsoCountryCode` in `AddressTest` (`GB = IsoCountryCode.of("GB")`); move
  `CountryTest`'s cases into `LocaleTest`; delete both stand-in files.
- [ ] **Step 3:** `./gradlew build` → FAIL (types don't exist).
- [ ] **Step 4:** Implement per Interfaces; `of` uses `java.util.Locale.getISOCountries()` to validate,
  `new java.util.Locale.Builder().setRegion(code).build()` for `getDisplayCountry(java.util.Locale.ENGLISH)` and
  `getISO3Country()`; numeric code and official name stay null. Update `GeographicAddress` and `Story`.
- [ ] **Step 5:** `./gradlew build` → PASS, `./gradlew :example-terminal:run` output unchanged.
- [ ] **Step 6: Checkpoint.**

### Task 2: Metrics and units

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/quantity/{Metric,SystemOfUnits,Unit,BaseUnit,DerivedUnitTerm,DerivedUnit,Units}.java`
- Test: `archetypes/src/test/java/dev/archetypes/quantity/{UnitTest,UnitProperties}.java`

**Interfaces:**
- Produces:
  - `interface Metric { String name(); String symbol(); String definition(); }` (symbol, definition nullable; Table 10.2; Decision 3)
  - `record SystemOfUnits(String nameOfSystem, String nameOfStandardizationBody)`; `static final SystemOfUnits SI = new SystemOfUnits("SI", "BIPM")`
  - `sealed interface Unit extends Metric permits BaseUnit, DerivedUnit { SystemOfUnits systemOfUnits(); List<DerivedUnitTerm> terms(); default Unit times(Unit other); default Unit per(Unit other); }` (systemOfUnits nullable)
  - `record BaseUnit(String name, String symbol, String definition, SystemOfUnits systemOfUnits) implements Unit`;
    `terms()` is `[this^1]`, or empty for `Units.ONE`
  - `record DerivedUnitTerm(BaseUnit unit, int power)` (power ≠ 0)
  - `record DerivedUnit(List<DerivedUnitTerm> terms) implements Unit`; `static Unit of(List<DerivedUnitTerm> terms)`
    canonicalises per Decision 2 and returns `ONE`, a `BaseUnit` or a `DerivedUnit`
  - `final class Units`: `METER, KILOGRAM, SECOND, AMPERE, KELVIN, MOLE, CANDELA` (names/symbols per Table 10.3),
    `MAN_HOUR`, `ONE` (name `"one"`, no symbol, no system)

- [ ] **Step 1: Write the failing tests**
  - `"§10.7 SI has seven base units in the SI system"`: names and symbols `m kg s A K mol cd`; each `systemOfUnits()` is `SI`
  - `"§10.9 a man-hour has no symbol and no system of units"`
  - `"§10.8 a derived unit is a product of units raised to powers"`: `METER.per(SECOND)` is a `DerivedUnit` with terms
    `[meter^1, second^-1]`, symbol `"m·s^-1"`, name `"meter·second^-1"`, system `SI`; `KILOGRAM.times(METER).per(SECOND).per(SECOND)` symbol `"kg·m·s^-2"`
  - `"§10.8 Table 10.4 examples"`: `METER.times(METER)` symbol `"m^2"`; `METER.times(METER).times(METER)` symbol `"m^3"`
  - Canonical form (Decision 2): `METER.times(SECOND).per(SECOND)` is `METER`; `METER.per(METER)` is `ONE`;
    `METER.per(SECOND)` equals `DerivedUnit.of([second^-1, meter^1])`; a unit mixing SI and `MAN_HOUR` has a null system and null symbol
  - Construction: `new DerivedUnitTerm(METER, 0)` → IAE; `new DerivedUnit(List.of())`, a single `meter^1` term, a
    repeated base unit, or a term on `ONE` → IAE (use `of` instead); blank base unit name → IAE
  - `UnitProperties` (jqwik over the seven SI units): `a.times(b).per(b)` equals `a`; `a.times(b)` equals `b.times(a)`
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces. `DerivedUnit`'s compact constructor copies and sorts the terms by unit name,
  then rejects the non-canonical shapes above; symbol is null if any term's symbol is; definition is null.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 3: Rounding

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/quantity/{RoundingStrategy,RoundingPolicy}.java`
- Test: `archetypes/src/test/java/dev/archetypes/quantity/{RoundingPolicyTest,RoundingProperties}.java`

**Interfaces:**
- Produces:
  - `enum RoundingStrategy { ROUND_UP, ROUND_DOWN, ROUND, ROUND_UP_BY_STEP, ROUND_DOWN_BY_STEP, ROUND_TOWARDS_POSITIVE, ROUND_TOWARDS_NEGATIVE }`
  - `record RoundingPolicy(RoundingStrategy strategy, Integer numberOfDigits, Integer roundingDigit, BigDecimal roundingStep)`
    (Table 10.7; the three attributes nullable, but each strategy requires its own: step strategies need
    `roundingStep > 0`, ROUND needs `numberOfDigits` and `roundingDigit` in 0–9, the rest need `numberOfDigits`; a
    missing one → IAE)
  - Factories: `roundUp(int)`, `roundDown(int)`, `round(int numberOfDigits, int roundingDigit)`,
    `roundUpByStep(BigDecimal)`, `roundDownByStep(BigDecimal)`, `roundTowardsPositive(int)`, `roundTowardsNegative(int)`
  - `BigDecimal apply(BigDecimal amount)` (Decision 9)

- [ ] **Step 1: Write the failing tests**: every example in Tables 10.7 and 10.8, as `compareTo`-equal values:
  - `"§10.10.3 numberOfDigits counts places either side of the point"`: 142.312 with `round(d, 5)` for d = 2, 1, 0, −1, −2 → 142.31, 142.3, 142, 140, 100; the −1 result's `toPlainString()` is `"140"`
  - `"§10.10.3 ROUND_UP moves away from zero"`: 4.45 → 4.5, −4.45 → −4.5 (1 digit)
  - `"§10.10.3 ROUND_DOWN moves towards zero"`: 4.45 → 4.4, −4.45 → −4.4
  - `"§10.10.3 ROUND compares the next digit with the rounding digit"`: digit 5: 4.45 → 4.5, −4.45 → −4.5; digit 6: 4.45 → 4.4, −4.45 → −4.4
  - `"§10.10.3 rounding by step"`: step 0.25, up: 4.45 → 4.50, −4.45 → −4.50; down: 4.25, −4.25
  - `"§10.10.3 towards positive and negative"`: positive: 4.5, −4.4; negative: 4.4, −4.5
  - `"§10.10.3 the VAT example"`: £1 × 0.175 = 0.175 → `round(2, 5)` → 0.18
  - A policy missing its required attribute, step ≤ 0, rounding digit 10 → IAE
  - `RoundingProperties` (jqwik, amounts from `BigDecimal` arbitraries with scale ≤ 6, digits 0–4): result scale ≤ digits;
    `|result − x| < 10^−digits`; ROUND_UP `|r| ≥ |x|`; ROUND_DOWN `|r| ≤ |x|`; towards positive `r ≥ x`; towards
    negative `r ≤ x`; ROUND with digit 5 equals `setScale(digits, HALF_UP)`; rounding twice equals rounding once
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement. Digit strategies map to `RoundingMode` UP, DOWN, CEILING, FLOOR; ROUND picks UP or DOWN
  from the first discarded digit of `|x|` (`|x|.movePointRight(d)`'s first fractional digit); step strategies
  divide by the step, `setScale(0, UP|DOWN)`, multiply back. Finish with `setScale(max(d, 0))` for digit strategies.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 4: Quantity

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/quantity/Quantity.java`
- Test: `archetypes/src/test/java/dev/archetypes/quantity/{QuantityTest,QuantityProperties}.java`

**Interfaces:**
- Consumes: `Unit`, `Units`, `RoundingPolicy` (Tasks 2–3)
- Produces: `record Quantity(BigDecimal amount, Unit metric)` with `add(Quantity)`, `subtract(Quantity)`,
  `multiply(BigDecimal)`, `multiply(Quantity)`, `divide(BigDecimal)`, `divide(Quantity)`, `round(RoundingPolicy)`,
  `boolean equalTo(Quantity)`, `greaterThan(Quantity)`, `lessThan(Quantity)`; value equality per Decision 5
  (§10.10, Tables 10.5–10.6; the component is named `metric` after the book's `getMetric()`)

- [ ] **Step 1: Write the failing tests**
  - `"§10.10.1 adding and subtracting need the same metric"`: 2 m + 3 m = 5 m; 2 m + 3 s → IAE with message starting `"§10.10.1"`
  - `"§10.10.1 operations leave both operands unchanged"`
  - `"§10.10.1 multiplying quantities multiplies their units"`: 2 m × 3 m = 6 m^2; 10 m ÷ 4 s = 2.5 m·s^-1
  - `"§10.10.1 a quotient in cancelling units is dimensionless"`: 6 m ÷ 2 m = 3 `ONE`; (2 m × 3 s) ÷ 3 s = 2 m, which then adds to 1 m
  - `"§10.10.3 division keeps high precision"`: 1 m ÷ 3 has 34 significant digits; 1 m ÷ 0 → `ArithmeticException`
  - `"§10.10.2 comparisons need the same metric"`: 1 kg vs 2 kg greater/less/equal; 1 kg vs 1 m → IAE
  - `"§10.10.2 amounts compare by value"`: `1.0 m` `equalTo` and `equals` `1.00 m`, same hash; `1 m` not equal to `1 s`
  - `"§10.10.3 rounding returns a new quantity in the same metric"`
  - Null amount or metric → NPE naming it
  - `QuantityProperties` (jqwik): `a.add(b).subtract(b)` equals `a`; `a.add(b)` equals `b.add(a)`; `a.multiply(k).divide(k)`
    equals `a` for non-zero k with ≤ 6 digits
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces and Decisions 5–7.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 5: Unit conversion

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/quantity/{StandardConversion,UnitConverter}.java`
- Test: `archetypes/src/test/java/dev/archetypes/quantity/UnitConverterTest.java`

**Interfaces:**
- Consumes: `Quantity`, `Unit` (Tasks 2, 4)
- Produces:
  - `record StandardConversion(Unit source, Unit target, BigDecimal conversionFactor)` (factor > 0, source ≠ target)
  - `record UnitConverter(List<StandardConversion> conversions)` (at least one, Figure 10.8; no two for the same
    source/target pair) with `Quantity convert(Quantity quantity, Unit targetUnit)` (Decision 13)

- [ ] **Step 1: Write the failing tests** (test unit: `INCH = new BaseUnit("inch", "in", "an imperial length", null)`)
  - `"§10.11 converting multiplies by the conversion factor"`: 10 in → m with factor 0.0254 = 0.254 m
  - `"§10.11 a missing conversion is refused"`: m → in with only in → m registered → `NoSuchElementException` naming both units
  - Same unit → the same quantity; factor 0, source = target, empty list, duplicate pair → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 6: Currency and Money

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/money/{Currency,Money}.java`
- Test: `archetypes/src/test/java/dev/archetypes/money/{CurrencyTest,MoneyTest,MoneyProperties}.java`

**Interfaces:**
- Consumes: `Metric`, `RoundingPolicy` (Tasks 2–3); `Locale`, `IsoCountryCode` (Task 1); `ValidityPeriod`
- Produces:
  - `record Currency(String alphabeticCode, String name, String definition, String numericCode, String majorUnitSymbol, String minorUnitSymbol, BigDecimal ratioOfMinorUnitToMajorUnit, ValidityPeriod validity, boolean iso, List<Locale> locales) implements Metric`
    (Table 11.2; definition, numericCode, minorUnitSymbol nullable; `symbol()` = `majorUnitSymbol`; locales 1..*;
    Decision 10)
  - `static Currency iso(String alphabeticCode, String majorUnitSymbol, String minorUnitSymbol, List<Locale> locales)`
    (Decision 12; ratio `10^defaultFractionDigits`, or 1 when that is ≤ 0) and
    `static Currency nonIso(String alphabeticCode, String name, String majorUnitSymbol, List<Locale> locales)` (no minor unit)
  - `record Money(BigDecimal amount, Currency currency)` with `add`, `subtract`, `multiply(BigDecimal)`,
    `divide(BigDecimal)`, `round(RoundingPolicy)`, `equalTo`, `greaterThan`, `lessThan` (Tables 11.5–11.6; Decisions 4–8)

- [ ] **Step 1: Write the failing tests**
  - `"§11.5 a currency is identified by its alphabetic code"`: two GBP instances differing only in name are equal
  - `"§11.5 an ISO currency has ISO codes"`: `iso("GBP", "£", "p", [GB])` has name `"British Pound"`, numeric `"826"`, ratio 100;
    `iso("JPY", "¥", null, [JP])` ratio 1; `iso("XXQ", …)` → IAE; a hand-built ISO currency with code `"gbp"` → IAE
  - `"§11.5 a non-ISO currency"`: `nonIso("AAM", "AAdvantage Mile", "mi", [new GeneralLocale("AA", "AAdvantage", null)])` is not ISO, ratio 1
  - `"§11.5 a currency without a minor unit has ratio 1"`: null minor symbol with ratio 100 → IAE; ratio ≤ 0 → IAE
  - `"§11.5 a currency is accepted in at least one locale"`: empty locales → IAE; the list is copied
  - `"§11.7.1 money adds only in the same currency"`: £2.50 + £1.25 = £3.75; £1 + €1 → IAE starting `"§11.7.1"`
  - `"§11.7.1 money scales by a number"`: £10 × 1.5 = £15; £10 ÷ 3 has 34 significant digits
  - `"§11.7.2 money compares only in the same currency"`; £1 vs €1 → IAE starting `"§11.7.2"`
  - `"§11.7.3 rounding money"`: £0.175 `round(2, 5)` = £0.18
  - `"§11.7 amounts compare by value"`: £10 equals £10.00, same hash
  - `MoneyProperties` (jqwik): add then subtract gives back the original; add commutes; `a.add(b).greaterThan(a)` for positive `b`
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces. `iso` uses `java.util.Currency.getInstance` (`getDisplayName(java.util.Locale.ENGLISH)`, `getNumericCodeAsString()`, `getDefaultFractionDigits()`).
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 7: Exchange rates and the currency converter

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/money/{ExchangeRate,CurrencyConverter,InMemoryCurrencyConverter}.java`
- Modify: `archetypes/src/main/java/dev/archetypes/common/ValidityPeriod.java` (add `overlaps`)
- Test: `archetypes/src/test/java/dev/archetypes/money/CurrencyConverterTest.java`, `archetypes/src/test/java/dev/archetypes/common/ValidityPeriodTest.java`

**Interfaces:**
- Consumes: `Currency`, `Money` (Task 6)
- Produces:
  - `boolean ValidityPeriod.overlaps(ValidityPeriod other)` (half-open; open ends extend forever)
  - `record ExchangeRate(Currency fromCurrency, Currency toCurrency, BigDecimal rate, ValidityPeriod validity)` (§11.8.1; rate > 0, currencies differ)
  - `interface CurrencyConverter` (§11.8.2): `void addExchangeRate(ExchangeRate rate)`;
    `List<ExchangeRate> exchangeRates(Currency from, Currency to, ValidityPeriod window)` (rates overlapping the
    window, earliest first, open start first); `Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, Instant at)`;
    `default Money exchange(Money amount, Currency to, ExchangeRate rate)`
  - `final class InMemoryCurrencyConverter implements CurrencyConverter` (Decision 14)

- [ ] **Step 1: Write the failing tests**
  - `ValidityPeriodTest`: adjacent periods `[a, b)` and `[b, c)` don't overlap; `ALWAYS` overlaps everything; `from(b)` overlaps `between(a, c)` when a < b < c
  - `"§11.8.2 exchanging applies the rate"`: €100 at EUR→USD 0.860453 = $86.0453 (unrounded)
  - `"§11.8.2 the rate must match both currencies"`: £100 with a EUR→USD rate → IAE starting `"§11.8.2"`; €100 to GBP with it → IAE
  - `"§11.8.1 rates have a history"`: add EUR→USD `[Jan, Feb)` then `[Feb, ∞)`; `exchangeRateAt(Feb 10)` is the second;
    `exchangeRates(EUR, USD, ALWAYS)` returns both, January's first; USD→EUR finds nothing
  - Overlapping rate for the same pair → IAE (Decision 14); same validity for a different pair is fine
  - `ExchangeRate`: rate 0, same currency both sides → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 8: Terminal story v2 and roadmap

**Files:**
- Modify: `example-terminal/src/main/java/dev/archetypes/example/terminal/Story.java`,
  `example-terminal/src/test/java/dev/archetypes/example/terminal/StoryTest.java`, `ROADMAP.md`

**Interfaces:**
- Consumes: `Quantity`, `Units.MAN_HOUR`, `Currency.iso`, `Money`, `RoundingPolicy` (Tasks 2–6)

- [ ] **Step 1:** Extend `StoryTest` with a seventh line:
  `"7. Alice logs 7.5 man-hours at £18.37 an hour: £137.78 (137.775 before rounding)"`.
- [ ] **Step 2:** `./gradlew :example-terminal:test` → FAIL.
- [ ] **Step 3:** In `Story`, after step 6: a `Quantity` of 7.5 `MAN_HOUR`, GBP via `Currency.iso("GBP", "£", "p",
  List.of(IsoCountryCode.of("GB")))`, `new Money(new BigDecimal("18.37"), gbp).multiply(hours.amount())`, rounded
  with `RoundingPolicy.round(2, 5)`; print amounts with `toPlainString()`.
- [ ] **Step 4:** `./gradlew build` → PASS; `./gradlew :example-terminal:run` prints seven lines.
- [ ] **Step 5:** `ROADMAP.md`: tick Quantity and Money, set the Phase 4 plan line, move Payment and PaymentMethod
  into Phase 5's list, record the extras from *Core and extras*, set *Current phase* to 5 and *Last updated*.
- [ ] **Step 6: Checkpoint.**
