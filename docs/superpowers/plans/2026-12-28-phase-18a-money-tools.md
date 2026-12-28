# Phase 18a: Money tools Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show the library's money chapter through the Spring app: exchange rates and the converter (stored, with a back-office page), an order's totals in another currency, and how each payment was made.

**Architecture:** A `JpaCurrencyConverter` implements the library's `CurrencyConverter` over two new tables; `ExchangeRateController` exposes currencies, types, rates and conversions. `OrderController` converts an order's totals on request. `NewOrderEvent` builds a `PaymentMethod` from a `method` object, and `OrderHistory` names it. The web app gets an Exchange rates page, a "Show in" select on the order's totals, and a "Paid by" control on the payment forms.

**Tech Stack:** Java 25, Spring Boot 4.2 (JPA, Flyway, H2), React 19 + Mantine 9 + TanStack Query, Vitest + MSW, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-28-money-tools-design.md`

## Global Constraints

- App-level only: nothing in `archetypes/` changes.
- Amounts and rates are `BigDecimal` strings end to end; `MoneyView` stays unrounded.
- A card is never accepted or stored by full number: the API takes `last4` (exactly four digits) and stores `•••• <last4>`.
- An order is converted at the untyped rate valid at its `dateCreated`; no rate means `rate: null` and null amounts, never the nearest rate.
- Error mapping as now: `IllegalArgumentException`→400, `RuleViolationException`→409, missing value→400. A library overlap refusal (`IllegalArgumentException`) on a rate is mapped to 409 in `ExchangeRateController` because it's a conflict with stored state.
- Flyway migration `V12__exchange_rates.sql`.
- JaCoCo floors: Spring 0.99 line, 0.98 branch. Prefer if/else to enum switches.
- Web: `npx prettier --write src`; tests with Vitest + MSW; `DemoPageTest` lists the API path prefixes used by `example-web/src/api/*.ts`.
- Conventional Commits; commit only when the user asks.

## Review Focus

- A rate whose validity is open-ended (no `validTo`) followed by a later rate for the same pair: the library refuses the overlap (409); the page explains it.
- Converting at an instant exactly on a rate's `validTo`/`validFrom` boundary: whatever `ValidityPeriod.contains` says, the API and the order view agree.
- A cheque or card payment on a refund: the method is recorded and summarised the same way as on a payment.
- An order whose currency has no rate to any other currency: "Show in" still lists the others and shows the no-rate message.
- `last4` with spaces or letters (`"42 4"`, `"abcd"`): 400, nothing recorded.

---

### Task 1: Rates storage and the JPA converter

**Files:**
- Create: `example-spring/src/main/resources/db/migration/V12__exchange_rates.sql`
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/money/{ExchangeRateEntity,ExchangeRateTypeEntity,ExchangeRateRepository,ExchangeRateTypeRepository,JpaCurrencyConverter}.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/money/JpaCurrencyConverterTest.java`, extend `.../schema/SchemaMigrationTest.java`

**Interfaces:**
- Produces: `JpaCurrencyConverter implements CurrencyConverter` (`@Component`, `@Transactional`), constructor `(ExchangeRateRepository, ExchangeRateTypeRepository, CurrencyRegistry)`.

- [ ] **Step 1: Write failing tests** in `JpaCurrencyConverterTest` (`@SpringBootTest`, unique currencies per test are not possible, so use unique type identifiers and distinct validity windows): `storesAndFindsARate`, `refusesAnOverlapOfTheSamePairAndType` (`IllegalArgumentException`), `allowsAnOverlapOfADifferentType`, `refusesAnUnknownType`, `findsTheRateValidAtAnInstant` (and empty outside), `untypedQueriesSeeOnlyUntypedRates`, `exchangeRatesOverlappingAWindowEarliestFirst`, `storesAndFindsTypes`, `applicableRatesIgnoreRulesAndReturnTheRatesValidAt` (types carry no rules here). `SchemaMigrationTest` gains `exchange_rate` and `exchange_rate_type`.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*JpaCurrencyConverterTest' --tests '*SchemaMigrationTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.** Tables: `exchange_rate_type(identifier varchar(64) pk, description varchar(255), valid_from timestamp, valid_to timestamp)`, `exchange_rate(id uuid pk, from_currency char(3), to_currency char(3), rate decimal(19,9), valid_from timestamp, valid_to timestamp, rate_type varchar(64) null references exchange_rate_type)`. Overlap check mirrors `InMemoryCurrencyConverter` (read it and reuse the same rule and message).
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 2: Rates API

**Files:**
- Create: `.../web/ExchangeRateController.java`, `.../web/NewExchangeRate.java`, `.../web/NewExchangeRateType.java`, `.../web/ExchangeRateView.java`, `.../web/CurrencyView.java`
- Test: `.../web/ExchangeRateApiTest.java`

**Interfaces:**
- Consumes: Task 1's `JpaCurrencyConverter` (as `CurrencyConverter`).
- Produces: `GET /api/currencies`; `GET|POST /api/exchange-rate-types`; `GET|POST /api/exchange-rates?from&to&type`; `GET /api/conversions?amount&from&to&at&type`. `ExchangeRateView(from, to, rate, validFrom, validTo, type)`; `CurrencyView(code, name, symbol, minorUnitSymbol, ratio)`.

- [ ] **Step 1: Write failing tests:** `listsTheRegisteredCurrencies` (GBP, EUR, USD), `addsAndListsTypes` (duplicate 409), `addsARateAndFiltersRates`, `anOverlappingRateIs409`, `anUnknownTypeIs400`, `aNonPositiveRateOrSameCurrencyIs400`, `convertsAtTheRateValidThen` (amount `"100"` GBP→USD at 1.27 → `"127"`), `noRateIs404`, `convertsWithATypedRate`, `anUnknownCurrencyIs400`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.** Rates listed newest `validFrom` first. Conversion uses `exchangeRateAt` then `exchange`.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 3: An order in another currency

**Files:**
- Modify: `.../web/OrderController.java` (`find` takes `@RequestParam(required = false) String currency`), `.../web/OrderView.java` (`ConvertedTotals converted`)
- Test: `.../web/OrderConversionApiTest.java` (extends `OrderApiFixtures`)

**Interfaces:**
- Consumes: `CurrencyConverter`.
- Produces: `OrderView.converted` = `ConvertedTotals(currency, rate, rateValidFrom, total, discountedTotal, amountInvoiced, amountPaid, balance)`, null without the parameter. Every other `OrderView.of` caller passes null.

- [ ] **Step 1: Write failing tests:** `showsAnOrderInUsdAtItsDatesRate` (each amount × rate), `noRateGivesNullAmounts` (`rate` null, amounts null), `theOrdersOwnCurrencyIs400`, `anUnknownCurrencyIs400`, `noParameterNoConversion`. Update `OrderControllerTest`'s strict JSON with `"converted": null`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 4: Payment methods

**Files:**
- Modify: `.../web/NewOrderEvent.java` (`NewPaymentMethod method`), `.../web/OrderHistory.java`, `.../WidgetSaleRunner.java` (mask the card to `•••• 1111`)
- Test: `.../web/PaymentMethodApiTest.java` (extends `OrderApiFixtures`), `WidgetSaleRunnerTest` if it reads the card

**Interfaces:**
- Produces: `NewPaymentMethod(type CASH|CHEQUE|CARD, chequeNumber, accountName, accountNumber, bankName, bankAddress, bankIdentificationNumber, payee, dateWritten, association, last4, nameOnCard, expiry "YYYY-MM", billingAddress)` → `PaymentMethod`; card expiry is the end of that month, UTC. Summaries: " by cash", " by cheque <number>", " by card (<association> •••• <last4>)".

- [ ] **Step 1: Write failing tests:** `aPaymentByCash`, `aPaymentByCheque` (summary "Payment of £10.00 accepted by cheque 000123"), `aPaymentByCardStoresOnlyTheLastFour` (stored event JSON has `"•••• 4242"`, no other digits), `aRefundByCheque`, `aPurchasePaymentByCard`, `last4MustBeFourDigits` (`"42 4"`, `"abcd"`, `"12345"` → 400), `aChequeNeedsItsFields` (400), `anUnknownMethodIs400`, `noMethodIsRecordedAsBefore`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 5: Demo rates

**Files:**
- Create: `.../ExchangeRatesRunner.java` (`@Order(7)`, `@ConditionalOnProperty(WidgetSaleRunner.ENABLED)`, `@Transactional`)
- Test: `.../ExchangeRatesRunnerTest.java`

- [ ] **Step 1: Write failing test** `ratesForTheDemo`: type `card` exists; GBP→EUR and GBP→USD untyped rates valid now and 45 days ago; a card-typed GBP→USD rate valid now; the widget sale order converts to USD with a non-null rate; the widget sale's stored card reads `•••• 1111`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement:** untyped GBP→EUR 1.17 and GBP→USD 1.27 from 30 days ago to 30 days ahead, and 1.16 / 1.25 for the 30 days before that; card GBP→USD 1.24 now ±30 days.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 6: Back office

**Files:**
- Create: `example-web/src/api/money.ts`, `example-web/src/money/ExchangeRatesPage.tsx` (+ test), `example-web/src/orders/PaidBy.tsx` (+ test)
- Modify: `example-web/src/api/types.ts`, `example-web/src/api/orders.ts` (`getOrder(id, currency?)`), `example-web/src/layout/Shell.tsx` (nav "Exchange rates" after Rules), the router, `example-web/src/orders/OrderPage.tsx` (+ test), `example-web/src/orders/MoneyActions.tsx` (+ test), `example-web/src/orders/lifecycle.ts`

**Interfaces:**
- Consumes: Tasks 2–4 API shapes.
- Produces: `PaidBy` component with value `NewPaymentMethod | undefined`; every mutation invalidates `["order", id]`, `["orders"]`, `["stock"]`; rate mutations invalidate `["exchange-rates"]`.

- [ ] **Step 1: Write failing tests:** the rates page lists currencies, types and rates, posts `{from, to, rate, validFrom, type}` from Add rate, shows a 409 refusal, and converts (posts nothing, GETs `/api/conversions?...`, shows "£100.00 = $127.00 at 1.27"). Order page: choosing "USD" in Show in GETs `?currency=USD` and shows the converted totals with "at 1.27 from …"; a null rate shows "No GBP→USD rate on …". `PaidBy`: Card posts `method: {type: "CARD", association, last4, nameOnCard, expiry, billingAddress}`; Cheque likewise; Not recorded posts no `method`. Take payment opens the Paid by form before sending.
- [ ] **Step 2: Run** `cd example-web && npx vitest run` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `npx prettier --write src && cd .. && ./gradlew :example-web:build` — Expected: PASS.

### Task 7: Journey and docs

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/exchange-rates.feature`
- Modify: `ROADMAP.md`

- [ ] **Step 1: Write the five scenarios** from the spec's Testing section with the existing generic steps.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` — Expected: PASS.
- [ ] **Step 3: Roadmap:** a ticked Phase 18a section; Status points at Phase 18b.
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS.
