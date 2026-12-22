# Phase 7v: PartyRelationship, CRM and Inventory on JPA Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Spring app gets JPA-backed implementations of two more of the library's manager interfaces,
`PartyRelationshipManager` (`JpaPartyRelationshipManager`) and `Inventory` (`JpaInventory`), on tables that Flyway
migrations create, so that the roles parties play, the relationships between them, the stock, reservations,
waiting list and purchase-order links survive the database as parties, products and orders already do. CRM's
`CustomerCommunicationManager` was planned last, to be cut first if the phase ran long, and was cut (Decision 10).

**Why next:** #19 in the agreed order of extras, one of the Spring app extras Phase 6 identified ("PartyRelationship,
CRM and Inventory on JPA"; Phase 6 plan, Scope: "Out, later if wanted"). It had to wait for 7u so its tables arrive
as migrations. 7m (restock policy) deferred "inventory in the Spring app (7v)"; 7q deferred storing party
preferences "with the JPA work (7u/7v)"; 7j deferred "services in the Spring app".

**Architecture:** `example-spring` only; the library is untouched (Phase 6 constraint). Per archetype, as Phase 6
laid down: `…Entity` classes that never leave their manager, a `…Mapper` or `…Json` of pure functions, Spring Data
repositories, and a `Jpa…` `@Component @Transactional` implementing the library interface with the in-memory
manager's behaviour. New schema comes as `V2__party_relationship.sql` and `V3__inventory.sql` beside V1.
`JpaPartyRelationshipManager` looks parties up through the `PartyManager` bean (the JPA one), as the in-memory
manager takes a `PartyManager`.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.1 (managers), §6 (the Spring app). Phase 6 plan
`2026-12-02-phase-6-spring-app.md` (Decisions 3, 4, 6), Phase 7u plan "How to change the schema from now on".
Book: ch 5 §5.3–5.7 (roles, relationships, constraints), ch 8 §8.4–8.9 (inventory). Persistence itself is **beyond
the book**.

## Global Constraints

- Earlier plans' constraints apply (Phase 6's in particular: the library gains no dependency, annotation or code
  change; entities stay inside the `Jpa…` managers; round-trip tests save, flush, clear and reload, comparing with
  `equals` and field by field). JaCoCo floors hold (library 99%/99%, Spring 99%/98%); none is lowered.
- Schema: new `V<n>__<what>.sql` migrations only; V1 is never edited; `SchemaMigrationTest` lists every table;
  Hibernate stays on `ddl-auto=validate`.
- **Git:** branch `phase-7v-jpa-party-crm-inventory`, from `main` once 7u lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Contract tests are rewritten, not shared** (Phase 6 Decision 6 still holds). The library has no
   `java-test-fixtures` and publishing its tests would change it, which this phase may not. Each `Jpa…Test` runs the
   cases of the matching in-memory test class(es) that apply, against the database, with a flush-and-clear between
   arrange and act/assert so every read comes from the tables.
2. **Role and relationship types are rows keyed by name.** The in-memory manager matches types by name and lets the
   first definition win (§5.7); here that registry is `party_role_type` / `party_relationship_type` with the name as
   primary key, saved when a role or relationship is first recorded with it. Their constraints are element
   collections (`party_role_type_constraint`, `party_relationship_type_constraint`), their requirements a `RuleSet`
   JSON column (`RuleSetJson`), as a price's preconditions are.
3. **A role is a row keyed by its identifier, with no foreign key to `party`.** A role outlives its party's deletion in
   the in-memory manager (`findPartyByPartyRoleIdentifier` then returns empty), so the row must too.
4. **A relationship is a row with a surrogate `seq` key** and a unique (client, supplier, type name) constraint. The
   library gives relationships no identity; `seq` gives `relationshipsOf` its "order formed".
5. **Inventory: one row per entry, per instance in stock, per current or waiting request.** `inventory_entry`
   (keyed by product identifier) holds the entry's product type and policies as JSON, and its linked purchase
   orders as an ordered element collection. `inventory_stock` (keyed by serial number) holds the instance as JSON,
   its arrival time and an insertion `seq`, and the identifier of the reservation holding it, if any: the one source
   of truth for what is reserved. `reservation_request` holds a request, WAITING or RESERVED, with its date actioned
   and copied cancellation policy once reserved. `used_reservation_identifier` keeps every request identifier ever
   accepted, as `retired_party_identifier` does for parties.
6. **Orders are recomputed, not stored twice.** Stock is ordered by (arrived, seq), which is where the in-memory
   manager inserts; the waiting list by (date received, seq); reservations by a `reserved_seq` set when reserved.
   A reservation's instances are its stock rows in stock order, which is the order they were taken in, since a later
   arrival never moves ahead of an earlier one.
7. **Product types and instances in the inventory are JSON snapshots** (`ProductJson`): an instance keeps the version
   of its type it was made with (`ProductInstance` Javadoc), so it can't point at the catalog's current row.
   `ProductJson` covers types, features, prices, sale prices (offered or arbitrary), batches and instances; signatures
   and money go through `LibraryJson`. `PartySummary` JSON moves from `OrderEventsJson` to `LibraryJson`, now that
   two archetypes store it, and `RuleContextJson` is added for a request's context and a restock policy's context.
8. **Services are not in this phase.** A `CapacityManager` is behaviour, not data, so a service entry can't be stored
   as one; storing it needs a host-side registry of capacity managers by service type. `JpaInventory` answers the
   service queries as for an inventory with no service entries (empty), and `addServiceInventoryEntry`,
   `addServiceInstance` and `updateServiceInstance` throw `UnsupportedOperationException` naming this decision.
9. **Party preferences stay unstored** (7q Decision 7 stands). A preference's weight is a `Quantity`, whose `Unit`
   (base or derived, with its system of units) has no column or JSON shape in the app yet, and its type's `thing` is
   an open `UniqueIdentifier` the app can't rebuild without knowing its class. Both want the same Quantity storage
   as measured products (7h's deferral), so they belong together in a later phase.
10. **CRM is cut from this phase.** The plan was one row per case (identifier, `seq`, raised-by role) with the whole
    case as JSON, plus a table of communication identifiers ever used. It needs JSON for the whole case tree,
    including a communication's from and to `Address`es, whose four kinds the app so far stores only as
    `party_address` columns, and a second copy of the in-memory manager's rules (§6.6–6.7) with its 314-line test
    ported. That is a phase of its own, so it was cut rather than squeezed in.
11. **Known gaps, documented on the managers:** finders filter in Java after loading the relevant rows (as the
    catalog's feature finders do); `seq` counters are read and incremented without locking, so like the in-memory
    managers they assume one writer; the requester-name match uses Java's `equalsIgnoreCase` on loaded rows.

## Not in this phase

- CRM on JPA (Decision 10); services in the inventory (Decision 8); party preferences (Decision 9).
- Web endpoints; a persistent H2 profile; wiring the new managers into `WidgetSaleRunner` (it keeps its in-memory
  ones for the parts the widget sale doesn't persist).

## As built (2026-12-22)

- `JpaPartyRelationshipManager` (`partyrelationship/`): five entities (role type, role type constraint as an
  element collection of `PartyKind`, relationship type, relationship type constraint embeddable, role,
  relationship), four repositories, `PartyRelationshipMapper`; V2 adds six tables. Task 1's tests were written with
  the implementation and first run green, so their red wasn't observed separately; Tasks 2 and 3 were seen red first
  (compile failures for Task 2; 40 of 40 inventory cases failing against a skeleton `JpaInventory` for Task 3).
- `JpaInventory` (`inventory/`): four entities, four repositories; V3 adds five tables. The waiting list is served
  in a loop that re-queries after each reservation, so each pass sees the marks the last one made.
- `ProductJson`, `RuleContextJson`, `RuleSetJson.node`/`ruleSet` (node-level forms of the existing string methods)
  and `LibraryJson.partySummary` (moved from `OrderEventsJson`, whose JSON is unchanged).
- Tests: `JpaInventoryTest` and `JpaInventoryPurchaseOrdersTest` are the library's `InventoryTest`,
  `ReservationTest` and `PurchaseOrdersTest` bodies ported nearly verbatim; the value-only cases (`reservationShape`,
  `identity`, and `RestockPolicyTest`'s record checks) were left in the library. Each call goes through a test-only
  `Reloading` proxy that flushes and clears the persistence context after every call, so every read comes from
  the tables.

## Review Focus

1. Each `Jpa…Test` covers the in-memory cases that apply and pins the same exception types and sections.
2. Waiting-list, stock and reservation order after interleaved, out-of-time-order arrivals and requests matches
   the in-memory inventory.
3. A reservation's instances, actioned date and copied cancellation policy survive a reload; a fulfilled or
   cancelled request's identifier can't be reused after a reload.
4. V2/V3 against the entities: types, lengths, nullability and named constraints (the parts validation won't check).
5. The moved `PartySummary` JSON leaves `OrderEventsJson`'s output unchanged (its tests stay green untouched).

### Task 1: PartyRelationship on JPA
- [x] Failing tests: `partyrelationship/PartyRelationshipMapperTest.java` (types round-trip with constraints and
      requirements) and `partyrelationship/JpaPartyRelationshipManagerTest.java` (the cases of
      `InMemoryPartyRelationshipManagerTest` and `RequirementsTest`, plus a full round trip); `SchemaMigrationTest`
      lists the new tables. (Red not observed separately; see As built.)
- [x] `V2__party_relationship.sql`, entities, repositories, mapper and `JpaPartyRelationshipManager`
      (Decisions 2–4); green.

### Task 2: JSON for inventory values
- [x] Failing tests: `product/ProductJsonTest.java`, `rule/RuleContextJsonTest.java`, `LibraryJsonTest` for party
      summaries; observe red.
- [x] `ProductJson`, `RuleContextJson`, `LibraryJson.partySummary` (moved from `OrderEventsJson`) (Decision 7); green,
      `OrderEventsJsonTest` untouched.

### Task 3: Inventory on JPA
- [x] Failing tests: `inventory/JpaInventoryTest.java` (the goods cases of `InventoryTest`, `ReservationTest`,
      `PurchaseOrdersTest` and `RestockPolicyTest`, plus round trips and the unsupported service operations);
      `SchemaMigrationTest` lists the new tables. Observe red.
- [x] `V3__inventory.sql`, entities, repositories and `JpaInventory` (Decisions 5, 6, 8, 11); green.

### Task 4: CRM on JPA (cut first)
- Cut (Decision 10); not built.

### Task 5: Verify
- [x] `./gradlew build -q` green with coverage floors met.

### Task 6: Close out
- [ ] Independent review; tick 7v on `ROADMAP.md`; ask before committing.
