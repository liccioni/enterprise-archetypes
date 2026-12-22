# Phase 7x: Web Endpoints and the H2 Console Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Spring app answers HTTP. A small, read-mostly JSON API over the JPA-backed managers shows parties,
catalogued product types with their rule-guarded prices, and orders; one write endpoint adds a party. The H2 console
is available only under an explicit `dev` profile, bound to localhost.

**Why next:** #21, the last of the agreed extras. Until now the only way to see the archetypes on JPA was the startup
runner's four lines; an API lets a reader poke at the same data (`bootRun` still tells the widget sale, so there is
something to look at) and the console shows the tables Flyway made in 7u.

**Architecture:** `example-spring` only; the library is untouched and gains no dependency. A new `web` package holds
three `@RestController`s (`PartyController`, `ProductController`, `OrderController`), their response records
(`…View`), and one `@RestControllerAdvice` (`ApiErrors`) that turns the library's argument and rule errors into
RFC 9457 `ProblemDetail` 400s. Controllers talk only to the library's manager interfaces (`PartyManager`,
`ProductCatalog`, `OrderManager`), never to entities or repositories, so entities stay inside the `Jpa…` managers
(Phase 6's constraint). Responses are plain records serialised by Boot's Jackson 3 (`tools.jackson`); a price's
preconditions reuse `RuleSetJson`, the app's existing JSON for rule sets. A `dev` profile
(`application-dev.properties`) turns the H2 console on, binds the server to `127.0.0.1` and gives the in-memory
database a fixed name so the console can find it.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §6 (the Spring app). Phase 6 Spring plan. Not a
book topic: everything here is **beyond the book**.

## Global Constraints

- Earlier plans' constraints apply (Phase 6's: the library gains no dependency, entities stay inside the `Jpa…`
  managers; 7u's: no `ddl-auto` change, schema only through migrations). This phase adds **no** migration and no
  table.
- 7v (PartyRelationship, Inventory and CRM on JPA) lands in parallel and adds beans and tables; this phase adds no
  endpoint for them.
- JaCoCo floors hold (library 99%/99%, Spring 99%/98%); never lower one.
- **Git:** branch `phase-7x-web-endpoints`, from `main` once 7u lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Boot 4's module names, verified by building.** `spring-boot-starter-webmvc` (Boot 4's name for the servlet
   stack, with embedded Tomcat and Jackson 3 message conversion), `spring-boot-h2console` (Boot 4 moved the console's
   auto-configuration out of `spring-boot-autoconfigure`) and, for tests, `spring-boot-starter-webmvc-test`
   (`@AutoConfigureMockMvc`, `MockMvcTester`).
2. **The endpoints** (all under `/api`, JSON only):

   | Method and path | Shows | Bad input |
   | --- | --- | --- |
   | `GET /api/parties?name=` | parties known by that name (§4.4) | `name` missing or blank → 400 |
   | `GET /api/parties/{id}` | one party | malformed id → 400; unknown → 404 |
   | `POST /api/parties` | adds a person or organization; 201 + `Location` | missing/blank fields, unknown kind, bad JSON → 400 |
   | `GET /api/parties/{id}/orders?role=` | orders in which the party plays a role (§9.4) | unknown role → 400 |
   | `GET /api/products?name=` / `?category=` / `?catalogIdentifier=` | catalogued types (§7.11) | none or more than one filter → 400 |
   | `GET /api/products/{id}` | a type with all its prices and their rule sets | malformed id → 400; unknown → 404 |
   | `GET /api/products/{id}/prices?quantity=&at=` | the prices whose rules hold for that quantity at that instant (§7.22, §12) | `quantity` < 1 or not a number, `at` not ISO-8601 → 400 |
   | `GET /api/orders/{id}` | an order: status, parties, lines, totals, amount paid, balance | malformed id → 400; unknown → 404 |

   Read-mostly: the one write is adding a party, enough to show validation. Orders are not written over HTTP: an
   order needs prices, taxes and events, which is the runner's story, not a form's.
3. **Views are hand-written records, not the library types or the stored JSON.** The library's records hold things
   that must not leave the server: an order's events carry `PaymentCard` numbers (and `OrderEventsJson` stores them),
   parties hold addresses and phone numbers. So `OrderView` has totals and the amount paid but **no events or
   payments**, and `PartyView` has id, kind, name, description and registered identifiers but **no addresses or
   preferences**. Money is `{amount: "2.25", currency: "GBP"}`: the amount a string, unrounded, without trailing
   zeros (the `DECIMAL` columns already strip them, see `Amounts`, and the library's arithmetic leaves arbitrary
   scale, e.g. `31.72500`), so a stored list price reads `2.5`. Rounding for display is the client's policy. An
   order's totals are `null` while it has no lines or charges (the library's `total()` has no currency then).
4. **Errors are `ProblemDetail`s; nothing the client sends gives a 500.** `ApiErrors` maps
   `IllegalArgumentException` (the library's constructor checks, e.g. a malformed identifier or a blank name, and the
   controllers' own checks: unknown kind, missing field, a string longer than its V1 column, quantity below 1, an
   `at` that isn't ISO-8601, and a price rule needing a fact a quote doesn't give, which `prices` catches from
   `pricesFor` alone and rethrows) to 400. `NoSuchElementException` in general is not mapped. Spring's own 400s (missing
   parameter, type mismatch such as an unknown role or `quantity=twelve`, unreadable JSON) come from Boot with
   `spring.mvc.problemdetails.enabled=true`. Unknown ids are 404 via `ResponseStatusException`. The advice is
   scoped to the `web` package, and `NullPointerException` is deliberately **not** mapped (request bodies are
   checked explicitly instead), so a genuine bug still shows as a 500. Detail text is the exception message, the
   library's own rule text; `server.error.include-stacktrace=never` is set explicitly.
5. **H2 console off by default, on only under `dev`, and only on localhost.** `application.properties` sets
   `spring.h2.console.enabled=false` explicitly; `application-dev.properties` sets it true, sets `server.address=127.0.0.1`
   and `spring.h2.console.settings.web-allow-others=false`, and names the database `jdbc:h2:mem:archetypes` so the
   console's JDBC URL is predictable. Run with `./gradlew :example-spring:bootRun --args=--spring.profiles.active=dev`
   and open `http://localhost:8080/h2-console` (user `sa`, empty password — an in-memory example database, not a
   secret). Loopback-only matters: the console will open any JDBC URL it is given, which is why it must never be
   reachable from another machine.
6. **No Spring Security.** Read-mostly example on localhost; adding Security would make every test about login.
   The console's own frame and CSRF needs don't arise without Security. Stated in the plan so a reviewer can disagree.
7. **Tests.** MockMvc (`@SpringBootTest` + `@AutoConfigureMockMvc` + `MockMvcTester`) for the API, on a database
   seeded in the test with the library's types through the managers. The console is a plain servlet, outside
   MockMvc's `DispatcherServlet`, so its tests start a real server on a random port and use `java.net.http`: without
   a profile `/h2-console` is 404; with `dev` it is 200 and the server's address is `127.0.0.1`. The positive test is
   what makes the negative one mean something.

## Review Focus

1. No view leaks: card numbers, addresses, telephone numbers, events and payments never appear in a response
   (a test asserts a reloaded paid order's JSON has no `cardNumber`/`4111`).
2. Every bad-input row of Decision 2's table is a 4xx in a test, never a 500, and the advice can't swallow a
   genuine server bug outside `web`.
3. The console can only come on under `dev`: off is explicit in `application.properties`, and the dev profile binds
   to `127.0.0.1`.
4. Controllers use only the manager interfaces; no entity or repository is imported in `web`.

### Task 1: Dependencies and the failing tests
- [x] Add `spring-boot-starter-webmvc`, `spring-boot-h2console`, `spring-boot-starter-webmvc-test` (Decision 1);
      dependencies resolve.
- [x] `web/PartyControllerTest`, `web/ProductControllerTest`, `web/OrderControllerTest` (every row of Decision 2,
      including the 4xx cases and the no-leak check); `web/H2ConsoleTest` (Decision 7), `web/MoneyViewTest`. Observe them red (21 of 24 failed; the three 404 checks
      passed already).

### Task 2: Endpoints
- [x] Views, controllers and `ApiErrors` (Decisions 2–4); the API tests go green.

### Task 3: The dev profile
- [x] `application.properties` (console off, problem details on) and `application-dev.properties` (Decision 5);
      `H2ConsoleTest` green; `./gradlew build -q` green with coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7x on `ROADMAP.md`; ask before committing.
