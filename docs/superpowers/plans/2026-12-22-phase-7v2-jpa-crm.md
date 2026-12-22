# Phase 7v part 2: CRM on JPA Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Spring app gets a JPA-backed implementation of the library's `CustomerCommunicationManager`
(`JpaCustomerCommunicationManager`), on tables a new Flyway migration creates, so that customer service cases, their
threads, communications, actions and outcomes survive the database as parties, relationships and inventory already
do. It finishes what Phase 7v part 1 cut (part 1 plan, Decision 10).

**Why next:** the remainder of #19 in the agreed order of extras ("PartyRelationship, CRM and Inventory on JPA";
Phase 6 plan, Scope: "Out, later if wanted"). Part 1 put PartyRelationship and Inventory on JPA and cut CRM because
it needs JSON for the whole case tree, including the four `Address` kinds, a second copy of the in-memory manager's
rules (§6.6–6.7), and its 314-line test ported. Part 1 built what CRM stands on: `JpaPartyRelationshipManager`
(CRM looks every role up there) and the `Reloading` test proxy.

**Architecture:** `example-spring` only; the library is untouched (Phase 6 constraint). As part 1 laid down: an
`…Entity` per table that never leaves its manager, a `…Json` of pure functions, Spring Data repositories, and a
`Jpa…` `@Component @Transactional` implementing the library interface with the in-memory manager's behaviour. New
package `dev.archetypes.example.spring.crm`: `CustomerServiceCaseEntity`, `UsedCommunicationIdentifierEntity`, their
repositories, `CrmJson` (the case tree) and `JpaCustomerCommunicationManager`, which takes the
`PartyRelationshipManager` bean (the JPA one), as the in-memory manager takes a `PartyRelationshipManager`.
`LibraryJson` gains `address` (all four kinds). Schema comes as `V4__crm.sql`.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.1 (managers), §6 (the Spring app). Phase 6 plan
`2026-12-02-phase-6-spring-app.md` (Decisions 3, 4, 6); Phase 7u plan "How to change the schema from now on";
Phase 7v part 1 plan (Decisions 1, 10, 11). Book: ch 6 §6.4–6.7 (cases, threads, communications, actions), ch 4
§4.10 (addresses). Persistence itself is **beyond the book**.

## Global Constraints

- Earlier plans' constraints apply (Phase 6's in particular: the library gains no dependency, annotation or code
  change; entities stay inside the `Jpa…` managers; round-trip tests save, flush, clear and reload, comparing with
  `equals` and field by field). JaCoCo floors hold (library 99%/99%, Spring 99%/98%); none is lowered.
- Schema: a new `V4__crm.sql` only; V1–V3 are never edited; `SchemaMigrationTest` lists every table; Hibernate stays
  on `ddl-auto=validate`.
- No web endpoints (7x, built in parallel, owns those and doesn't touch CRM).
- **Git:** branch `phase-7v2-jpa-crm`, from `main` once 7v part 1 lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **One row per case, the whole case as JSON** (part 1's Decision 10 design, kept). `customer_service_case` holds
   the identifier (primary key), an insertion `seq`, the raised-by role identifier (indexed, for `casesRaisedBy`) and
   the case as a JSON clob. A case is only ever read and replaced whole (every change returns "the new version of the
   case, which replaces the stored one"), its threads and communications have no life outside it, and nothing
   queries inside it but `nextCommunications`, which works within one case. Normalising threads, communications,
   actions, outcomes and their approvers into six-plus tables would buy no query the interface asks for.
2. **Communication identifiers ever used are rows** in `used_communication_identifier`, as
   `used_reservation_identifier` keeps reservation request identifiers. Identifiers are unique across all cases, and
   the "no communication X" check for a `previous` outside the thread needs them without loading every case. Cases
   are never deleted, so "ever used" is also "exists".
3. **`casesRaisedBy` is "in the order opened" by `seq`**, set once when the case is opened; a later change replaces
   the JSON but keeps the row and its `seq`, as the in-memory `LinkedHashMap.put` keeps an existing key's place.
4. **The rules are a second copy, method by method.** The in-memory manager can't be seeded with stored cases (it
   makes its own identifiers and keeps its maps private), so `JpaCustomerCommunicationManager` repeats its checks in
   the same order with the same exception types, sections and messages. Every check runs before anything is written,
   so a refused call leaves the tables as they were.
5. **Address JSON lives in `LibraryJson`**, beside signatures and money: a `kind` (`GEOGRAPHIC`, `TELECOM`, `EMAIL`,
   `WEB_PAGE`, the names `party_address.kind` uses), the kind's own fields, `validFrom`/`validTo`, and for a
   geographic address the whole `IsoCountryCode` (all six fields, as `party_address` keeps them). An unknown kind
   reads as `IllegalArgumentException`. `PartyMapper` keeps its columns; it isn't moved onto the JSON.
6. **`CrmJson` writes the case tree field by field**: case, threads, communications, actions, outcomes, routing;
   signatures through `LibraryJson.signature`, addresses through `LibraryJson.address`. A communication's
   participants (a `Set`) are written sorted by identifier, so the same case always gives the same JSON.
7. **The ported test wraps all three managers in `Reloading`**, so the parties and roles arranged in `@BeforeEach`
   are read back from their tables too, and the CRM manager's role checks go through `JpaPartyRelationshipManager`.
8. **Known gaps, documented on the manager:** a signature (a thread's terminator, an action's initiator or
   approvers, an outcome's approvers) authenticated with a `PartyAuthentication` other than the app's
   `AppAuthentication` is refused with `IllegalArgumentException`, as `LibraryJson.signature` refuses it, where the
   in-memory manager accepts it; `seq` is read and incremented without locking (one writer, as the in-memory manager
   assumes); concurrent changes to one case aren't detected (last write wins), since the row has no version column.

## Not in this phase

- Web endpoints for CRM; wiring the manager into `WidgetSaleRunner`.
- Party preferences (part 1's Decision 9 stands); services in the inventory (part 1's Decision 8 stands).
- Normalised tables for threads or communications (Decision 1); optimistic locking (Decision 8).

## As built (2026-12-22)

- `JpaCustomerCommunicationManager` (`crm/`): two entities, two repositories, `CrmJson`; V4 adds
  `customer_service_case` (with an index on `raised_by, seq`) and `used_communication_identifier`.
- `LibraryJson.address` both ways. `PartyMapper` is unchanged.
- Red was observed for every task: 3 of 9 `LibraryJsonTest` cases against stub `address` methods, 3 of 3
  `CrmJsonTest` cases against a stub `CrmJson`, and 17 of 17 manager cases against a stub manager that threw
  `UnsupportedOperationException` (the schema tests passed then, V4 and the entities already in place).
- Tests: `JpaCustomerCommunicationManagerTest` is the library's `CustomerCommunicationManagerTest` (12 cases) ported
  nearly word for word, only the setup changed, plus 5 more: a case built call by call reads back field by field
  against `CrmFixtures.fullCase`, an open case round trip, order opened kept after a change, a refused call writing
  nothing, and the foreign-authentication gap. `CrmJsonTest` adds 3 cases, `LibraryJsonTest` 3.

## Review Focus

1. `JpaCustomerCommunicationManagerTest` covers every case of the library's `CustomerCommunicationManagerTest` and
   pins the same exception types and sections; any message the in-memory test pins is pinned the same.
2. The order of checks in each method matches `InMemoryCustomerCommunicationManager` (which failure wins when two
   apply), and a refused call writes nothing (no case change, no identifier recorded).
3. A case's whole tree survives a reload field by field: all four address kinds, routing, participants, actions with
   possible and actual outcomes, approvers, initiator and terminator signatures.
4. `casesRaisedBy` keeps the order opened after later changes to an earlier case.
5. V4 against the entities: types, lengths, nullability and named constraints (the parts validation won't check).

### Task 1: Address JSON
- [x] Failing tests in `persistence/LibraryJsonTest.java`: each of the four kinds round-trips with every field set
      and with only the mandatory ones, validity kept; an unknown kind is refused. Observe red.
- [x] `LibraryJson.address` both ways (Decision 5); green.

### Task 2: Case JSON
- [x] Failing tests: `crm/CrmJsonTest.java` (a full case round-trips field by field; an open case with nothing
      optional round-trips; participants written sorted). Observe red.
- [x] `crm/CrmJson.java` (Decision 6); green.

### Task 3: CRM on JPA
- [x] Failing tests: `crm/JpaCustomerCommunicationManagerTest.java` (every case of `CustomerCommunicationManagerTest`
      through `Reloading`, plus a full round trip, the order kept after a change, and the foreign-authentication
      gap); `SchemaMigrationTest` lists the new tables. Observe red against a stub manager.
- [x] `V4__crm.sql`, entities, repositories and `JpaCustomerCommunicationManager` (Decisions 1–4, 7, 8); green.

### Task 4: Verify
- [x] `./gradlew build -q` green with coverage floors met.

### Task 5: Close out
- [ ] Independent review; tick 7v on `ROADMAP.md`; ask before committing.
