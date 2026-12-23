# Phase 12: Addresses on Add a party Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a party made on the demo page be ordered for, by adding addresses on create and to existing parties, through the library, JPA, API, page and a Cucumber journey.

**Architecture:** One new library operation, `PartyManager.addAddress`, built on a `Party.withAddress` copy method. The JPA manager appends to the stored address collection. The API shows addresses on `PartyView` and gains `POST /api/parties/{id}/addresses`. The page's existing `POST /api/parties` call starts sending addresses.

**Tech Stack:** Java 25, JUnit 6, AssertJ, Spring Boot 4.2 (Jackson 3), JPA on H2, plain JS page, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-23-addresses-on-add-a-party-design.md`

## Global Constraints

- Commit only when the user asks in that moment (CLAUDE.md); Conventional Commit messages (`feat:`, `test:`, `docs:`).
- No Flyway migration: `party_address` (V1) already holds every address kind.
- Errors: unknown or deleted party → `NoSuchElementException` "no party X" → 404; duplicate address → `IllegalArgumentException` "party X already has this address" → 400; malformed address → 400 as on create.
- JaCoCo floors stay met: library 0.99/0.99, Spring 0.99/0.98; e2e floor raised to the new measurement in Task 5.
- Page: every value goes in as text (`el`), every path segment through `enc`.

## Review Focus

1. Adding an address to a party whose identifier was deleted (retired) → 404 "no party X", nothing stored (Task 1, Task 2).
2. Adding an address equal to one the party already has, including after a JPA round trip → 400, still one copy (Task 1, Task 2).
3. Add a party with the postal first line filled but no city or country → 400 from the server, the form keeps what was typed (Task 4).
4. The address order after adding: the new one is last, and `NewOrder` still uses the first postal address (Task 2, Task 5).
5. An address with validity dates added over the API → stored and shown with them (Task 3).

---

### Task 1: `Party.withAddress` and `PartyManager.addAddress` in the library

**Files:**
- Modify: `archetypes/src/main/java/dev/archetypes/party/Party.java`, `Person.java`, `Organization.java`, `PartyManager.java`, `InMemoryPartyManager.java`
- Test: `archetypes/src/test/java/dev/archetypes/party/PersonTest.java`, `OrganizationTest.java`, `InMemoryPartyManagerTest.java`

**Interfaces:**
- Produces: `Party Party.withAddress(AddressProperties address)` (copy with the address appended; null → NPE "address"); `Party PartyManager.addAddress(PartyIdentifier id, AddressProperties address)`.

- [ ] **Step 1: Write the failing tests**
  - `PersonTest.withAddressAppendsAndKeepsTheRest`: a person with one home address, `withAddress(work)` → `addresses()` is `[home, work]`, every other component equal, the original unchanged.
  - `OrganizationTest.withAddressAppendsAndKeepsTheRest`: same for an organization.
  - `InMemoryPartyManagerTest`: `addsAnAddressToAStoredParty` (returned and re-found party both end with the new address); `refusesAnAddressForAnUnknownParty` (NoSuchElement "no party nobody"); `refusesAnAddressForADeletedParty` (same message); `refusesAnAddressThePartyAlreadyHas` (IAE "party <id> already has this address", still one copy); `refusesANullAddress` (NPE "address").
- [ ] **Step 2: Run** `./gradlew :archetypes:test --tests '*PersonTest' --tests '*OrganizationTest' --tests '*InMemoryPartyManagerTest'`. Expected: compile failure, `withAddress`/`addAddress` not found.
- [ ] **Step 3: Implement** `withAddress` in both records (a new record with the address list plus one) and `addAddress` in `InMemoryPartyManager` (look up, check duplicate with `addresses().contains`, replace the stored party).
- [ ] **Step 4: Run** `./gradlew :archetypes:build`. Expected: PASS, coverage floor met.

### Task 2: JPA `addAddress`

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/party/JpaPartyManager.java`, `PartyMapper.java` (make the `AddressProperties` → `AddressEmbeddable` mapping reachable)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/party/JpaPartyManagerTest.java`

**Interfaces:**
- Consumes: `PartyManager.addAddress` (Task 1).

- [ ] **Step 1: Write the failing tests** in `JpaPartyManagerTest`, each flushing and clearing the entity manager before re-reading: `addsAnAddressThatSurvivesAReload` (new address last); `refusesAnAddressForAnUnknownParty`; `refusesAnAddressForADeletedParty`; `refusesAnAddressThePartyAlreadyHasAfterAReload` (same messages as Task 1).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*JpaPartyManagerTest'`. Expected: FAIL (`addAddress` not implemented).
- [ ] **Step 3: Implement** by loading the `PartyEntity`, mapping it to check the duplicate against the library party, then appending the embeddable.
- [ ] **Step 4: Run** the same tests. Expected: PASS.

### Task 3: API — addresses on `PartyView` and `POST /api/parties/{id}/addresses`

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/AddressView.java`
- Modify: `PartyView.java`, `PartyController.java`, `NewParty.java` (make `address(NewAddress)` package-private so the new endpoint reuses it)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/PartyControllerTest.java` (a `@SpringBootTest`)

**Interfaces:**
- Produces: `record AddressView(String kind, String text, List<String> uses, Instant validFrom, Instant validTo)` with `static AddressView of(AddressProperties)`; `PartyView.addresses()`; `POST /api/parties/{id}/addresses` → 201 `PartyView`.

- [ ] **Step 1: Write the failing tests**
  - `GET /api/parties/{bob}` shows `addresses[0].kind` "GEOGRAPHIC", `text` "2 Mill Road, Manchester, M1 1AA, GB", `uses` ["home"]; a telecom shows "+44 0 161 4960123"; an email shows the address.
  - POST a postal address with `validFrom` "2027-01-01T00:00:00Z" to a party with none → 201, `addresses[0].validFrom` equals it, and `POST /api/orders` naming that party no longer gives "has no postal address".
  - The same address twice → 400 "already has this address"; an unknown party → 404 "no party nobody"; a GEOGRAPHIC address with no country → 400.
- [ ] **Step 2: Run** the new tests. Expected: FAIL (no `addresses` on the view; endpoint 404/405).
- [ ] **Step 3: Implement** `AddressView.of` (switch over the address kinds; join non-blank parts with ", " for geographic, spaces for telecom with "+" before the country code), the view field, and the endpoint. The controller checks the party exists first and throws `ResponseStatusException(NOT_FOUND, "no party X")`, as `PartyRolesController` does; `NoSuchElementException` stays unmapped outside the role controllers (Phase 11's `RoleApiErrors`).
- [ ] **Step 4: Run** `./gradlew build -x :example-e2e:jacocoTestCoverageVerification`. Expected: PASS.

### Task 4: Demo page

**Files:**
- Modify: `example-spring/src/main/resources/static/index.html`, `example-spring/src/test/java/dev/archetypes/example/spring/web/DemoPageTest.java` (only if the called-path set changes; `/api/parties/` already covers the new path)

- [ ] **Step 1:** Add the Postal address group (lines, city, post code, country, default "GB"), Phone (country code, area code, number) and Email to Add a party; build `addresses` from the filled groups, uses "home" for a person and "head office" for an organization. Replace the "through the API" sentence with one saying a postal address is needed to place orders.
- [ ] **Step 2:** On the party page, an Addresses section listing kind, text, uses and validity, and an "Add an address" form (kind select: postal, phone, email; the matching fields; a uses field defaulting to "home") posting to `/api/parties/{id}/addresses` and re-rendering the party.
- [ ] **Step 3: Run** `node --check` on the extracted script and `./gradlew :example-spring:test --tests '*DemoPageTest'`. Expected: PASS.
- [ ] **Step 4: Browser check:** add a person with a postal address and place an order for them; add a postal address to a party without one and see it listed; a postal line with no city shows the server's 400 and keeps the form filled.

### Task 5: Cucumber journey

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/addresses.feature`
- Modify: root `build.gradle.kts` (raise the e2e floor to the new measurement, rounded down to 0.01)

- [ ] **Step 1: Write the feature** over the API: add a party with postal, phone and email addresses (`the database has 3 rows in party_address`); add an address to an existing party (201, listed last); the same again → 400; an unknown party → 404; a party without a postal address can't be ordered for (400 "has no postal address"), then can after `POST /api/parties/{id}/addresses` (201).
- [ ] **Step 2: Run** `./gradlew :example-e2e:test`. Expected: PASS; add a step to `ApiSteps` only if one is missing.
- [ ] **Step 3:** Read the e2e JaCoCo report, raise the floor, `./gradlew build`. Expected: PASS.

### Task 6: Close-out

**Files:**
- Modify: `ROADMAP.md` (Status line; a "Phase 12: Addresses on Add a party" section; the API list), this plan (tick steps)

- [ ] **Step 1:** Update the docs; `./gradlew build`. Expected: PASS.
- [ ] **Step 2:** When the user asks: commit `feat: addresses on Add a party (Phase 12)` and open the PR.
