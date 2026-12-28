# Phase 18b: Quantity tools Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show the library's quantity chapter through the Spring app: units, derived units and conversions (stored, with a back-office page), the seven rounding strategies, money divided by a quantity, and products sold by measure.

**Architecture:** A `UnitRegistry` resolves unit references (built-ins from the library's `Units` plus added units in a new table) and parses derived-unit terms. A `JpaUnitConverter` builds the library's `UnitConverter` from stored conversions. `UnitController` exposes units, conversions, rounding and cost per unit. Product types gain an optional measure (`MeasuredProductType`), stored beside them, with a measured quote endpoint. The web app gets a Units page and a measured product's page and quote card.

**Tech Stack:** Java 25, Spring Boot 4.2 (JPA, Flyway, H2), React 19 + Mantine 9 + TanStack Query, Vitest + MSW, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-28-quantity-tools-design.md`

## Global Constraints

- App-level only: nothing in `archetypes/` changes.
- Amounts, factors and results are `BigDecimal` strings end to end; no floats.
- No silent conversion: no chained or inverse conversions; a missing conversion is a 404 (convert) or 400 (quote).
- Added units can't reuse a built-in's or an added unit's name or symbol (409).
- Error mapping as now: `IllegalArgumentException`→400, `RuleViolationException`→409. `ArithmeticException` from a zero divisor and `NoSuchElementException` from `UnitConverter.convert` are caught where they arise and turned into 400/404; neither is mapped globally.
- `decimal(19, 9)` columns refuse values they can't hold with a 400 before saving (the 18a lesson: never let H2 round a value to 0).
- Flyway migration `V13__units.sql`.
- JaCoCo floors: Spring 0.99 line, 0.98 branch. Prefer if/else to enum switches.
- Web: `npx prettier --write src`; required inputs' labels gain " *", so tests match them by regex; `DemoPageTest` lists the API path prefixes used by `example-web/src/api/*.ts`.
- Conventional Commits; commit only when the user asks.

## Review Focus

- A derived-unit reference with a zero power (`m^0`), a repeated term (`m m`), a trailing `/`, or a non-base unit: 400 naming the bad part.
- A conversion whose source or target is a derived unit (`m^2` → `cm^2`): stored and used like any other.
- A measured quote at an instant where no price is valid, or where two prices apply: same rule as the existing `/prices` quote.
- Rounding `-31.725` with each strategy: signs behave as the javadoc says (towards positive vs up).
- An added unit named like a built-in's name but not its symbol (`meter`): refused.

---

### Task 1: Units storage and the registry

**Files:**
- Create: `example-spring/src/main/resources/db/migration/V13__units.sql`
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/quantity/{UnitEntity,UnitRepository,UnitConversionEntity,UnitConversionRepository,UnitRegistry,JpaUnitConverter}.java`
- Test: `.../quantity/UnitRegistryTest.java`, `.../quantity/JpaUnitConverterTest.java`, extend `.../schema/SchemaMigrationTest.java`

**Interfaces:**
- Produces: `UnitRegistry` (`@Component`): `List<BaseUnit> all()` (built-ins first), `Unit unit(String reference)` (IAE naming the bad part), `String referenceOf(Unit)`, `BaseUnit add(String name, String symbol, String definition)` (IAE on a clash). `JpaUnitConverter` (`@Component`): `UnitConverter converter()`, `List<StandardConversion> conversions()`, `StandardConversion add(Unit source, Unit target, BigDecimal factor)`.

- [ ] **Step 1: Write failing tests.** `UnitRegistryTest`: `listsTheBuiltInsFirst` (m, kg, s, A, K, mol, cd, man-hour, 1), `resolvesSymbolsManHourAndOne`, `parsesDerivedUnits` (`m^2` → name "meter^2"; `kg*m/s^2` → symbol "kg·m·s^-2"; `m/s`), `refusesMalformedReferences` (`m^0`, `m m`, `m/`, `xyz`, empty) with the bad part in the message, `addsAUnitAndRefusesClashes` (symbol `m`, name `meter`, an added symbol twice), `referenceOfRoundTrips`. `JpaUnitConverterTest`: `storesAndUsesAConversion`, `refusesASecondConversionForAPair`, `refusesNonPositiveOrSameUnitOrUnholdableFactors`, `convertsDerivedUnits` (`m^2`→`cm^2` 10000), `noConversionThrowsNoSuchElement`. `SchemaMigrationTest` gains `unit`, `unit_conversion`, `product_type_measure`, `product_type_measure_unit`.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*UnitRegistryTest' --tests '*JpaUnitConverterTest' --tests '*SchemaMigrationTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.** Tables: `unit(symbol varchar(32) pk, name varchar(64) unique, definition varchar(255))`, `unit_conversion(id uuid pk, source varchar(128), target varchar(128), factor decimal(19,9), unique(source, target))`, `product_type_measure(product_type_id pk/fk, preferred_unit varchar(128))`, `product_type_measure_unit(product_type_id fk, unit varchar(128), pk both)`. The converter is rebuilt from rows on each `converter()` call.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 2: Units, conversions, rounding and cost-per-unit API

**Files:**
- Create: `.../web/UnitController.java` (records `UnitView`, `NewUnit`, `ConversionView`, `NewConversion`, `QuantityView`, `ConvertedView`, `RoundedView`, `CostPerUnitView` inside it)
- Test: `.../web/UnitApiTest.java`, `.../web/RoundingApiTest.java`, `.../web/CostPerUnitApiTest.java`

**Interfaces:**
- Consumes: Task 1.
- Produces: `GET|POST /api/units`, `GET /api/units/describe?unit`, `GET|POST /api/unit-conversions`, `GET /api/quantities/convert?amount&from&to`, `GET /api/rounding?amount&strategy&digits&roundingDigit&step`, `GET /api/cost-per-unit?amount&currency&quantity&unit`. `UnitView(symbol, name, definition, system)` where symbol is the reference.

- [ ] **Step 1: Write failing tests.** `UnitApiTest`: `listsUnits`, `addsAUnit` (201; clash 409; missing name 400), `describesADerivedUnit` (`kg*m/s^2`), `aMalformedReferenceIs400`, `addsAndListsConversions` (second for the pair 409; factor `0`, same unit, `0.0000000001` → 400), `convertsAQuantity` (`250` cm → m `"2.5"`, factor `"0.01"`), `noConversionIs404`. `RoundingApiTest`: an outline-style test over all seven strategies on `31.725` and `-31.725` (`ROUND_UP 2`→`31.73`/`-31.73`, `ROUND_DOWN 2`→`31.72`/`-31.72`, `ROUND 2 roundingDigit 5`→`31.73`, `ROUND_UP_BY_STEP 0.05`→`31.75`, `ROUND_DOWN_BY_STEP 0.05`→`31.70`, `ROUND_TOWARDS_POSITIVE 2`→`31.73`/`-31.72`, `ROUND_TOWARDS_NEGATIVE 2`→`31.72`/`-31.73`), `aStepStrategyWithoutAStepIs400`, `anUnknownStrategyIs400`. `CostPerUnitApiTest`: `dividesMoneyByAQuantity` (`18.37` GBP ÷ `1` man-hour → text "£18.37 per man-hour"; `10` GBP ÷ `4` kg → "£2.50 per kg"), `aZeroQuantityIs400`, `anUnknownCurrencyOrUnitIs400`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.** Check the exact rounding results against the library before asserting (run the test; a wrong expectation is fixed in the test only if the library's javadoc agrees).
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 3: Products sold by measure

**Files:**
- Create: `.../product/{ProductMeasureEntity,ProductMeasureRepository}.java` (or fields on `ProductTypeEntity`, whichever matches its mapping)
- Modify: `.../web/NewProduct.java` (`NewMeasure measure`), `.../web/ProductView.java` (`MeasureView measure`, `PriceView.perUnit`), `.../web/ProductController.java` (`GET /{id}/measured-quote`)
- Test: `.../web/MeasuredProductApiTest.java`; update strict JSON in existing product tests with `"measure": null` and `"perUnit": null`

**Interfaces:**
- Consumes: Task 1 (`UnitRegistry`, `JpaUnitConverter`).
- Produces: `NewMeasure(String preferred, List<String> possible)`; `MeasureView(UnitView preferred, List<UnitView> possible)`; `MeasuredQuoteView(QuantityView quantity, QuantityView inPreferred, PriceView price, MoneyView cost, CostPerUnitView costPerUnit)`.

- [ ] **Step 1: Write failing tests:** `createsAMeasuredProduct` (view shows measure and `perUnit` text "£3.00 per m"), `quotesInAnotherUnit` (250 cm → 2.5 m, cost `"7.5"`), `quotesInFeet` (10 ft → 3.048 m, cost `"9.144"`), `aUnitItIsntSoldInIs400`, `noConversionToThePreferredUnitIs400`, `aCountedProductCantBeQuotedByMeasureIs400`, `anUnknownUnitInTheMeasureIs400`, `countedProductsAreUnchanged`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.** Use `MeasuredProductType.costPerUnit(price)` and `MeasuredProductInstance.cost(price, converter)`; the price chosen exactly as the existing `/prices` quote chooses it for quantity 1.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 4: Demo units and cable

**Files:**
- Create: `.../UnitsRunner.java` (`@Order(8)`, `@ConditionalOnProperty(WidgetSaleRunner.ENABLED)`, `@Transactional`)
- Test: `.../UnitsRunnerTest.java`

- [ ] **Step 1: Write failing test** `unitsAndCableForTheDemo`: units `cm` and `ft` exist; conversions cm→m 0.01, m→cm 100, ft→m 0.3048; `CABLE-1` "Speaker cable" measured by m, also cm and ft, priced £3.00; a quote of 250 cm is £7.50.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS (InventoryRunnerTest and the list tests may need the extra product counted).

### Task 5: Back office

**Files:**
- Create: `example-web/src/api/units.ts`, `example-web/src/units/UnitsPage.tsx` (+ test), `example-web/src/products/MeasuredQuoteCard.tsx` (+ test)
- Modify: `example-web/src/api/types.ts`, `example-web/src/api/products.ts` (`measuredQuote`), `example-web/src/layout/Shell.tsx` (nav "Units" after Exchange rates), `example-web/src/App.tsx`, `example-web/src/products/ProductPage.tsx` (+ test), `example-web/src/products/ProductsPage.tsx` (+ test), `DemoPageTest` paths

**Interfaces:**
- Consumes: Tasks 2–3 API shapes.

- [ ] **Step 1: Write failing tests.** Units page: lists units (built-ins and added), Add unit posts `{name, symbol, definition}` and shows a 409; Derived units shows the library's name and symbol for a typed reference; Conversions lists and posts `{source, target, factor}`; Convert shows "250 cm = 2.5 m"; Rounding shows every strategy's result for the amount side by side with its explanation; Cost per unit shows "£18.37 per man-hour". Product page: a measured product shows "Sold by m, also in cm, ft", prices per unit, and the quote card GETs `/api/products/CABLE-1/measured-quote?amount=250&unit=cm` and shows "250 cm = 2.5 m: £7.50 at £3.00 per m"; a refusal is shown. Products list marks a measured product "by m". A counted product's page has no quote card.
- [ ] **Step 2: Run** `cd example-web && npx vitest run` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `npx prettier --write src && cd .. && ./gradlew :example-web:build` — Expected: PASS.

### Task 6: Journey and docs

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/units.feature`
- Modify: `ROADMAP.md`

- [ ] **Step 1: Write the five scenarios** from the spec's Testing section with the existing generic steps (rounding as a Scenario Outline).
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` — Expected: PASS.
- [ ] **Step 3: Roadmap:** a ticked Phase 18b section; Status points at Phase 19 (#36).
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS.
