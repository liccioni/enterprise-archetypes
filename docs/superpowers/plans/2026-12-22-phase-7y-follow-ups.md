# Phase 7y: the open follow-ups

**Goal:** close the three follow-ups left open by Phase 7: `OrderManager` saving back an order changed after the
fact (7n), the Spring app storing party preferences (7q, 7v) and the Spring app storing services in its inventory
(7v, Decision 8).

**Context:** the user asked (2026-12-22, via `/goal`) to complete these; the design calls below are Claude's, as
the hands-off arrangement allows. Built test-first on branch `phase-7y-follow-ups` and committed 2026-12-22 at the user's request.

## Decisions

1. **After-the-fact changes go through the manager, one method per change.** `OrderManager` gains
   `rejectItems(orderId, despatchOrDeliveryIdentifier, lineId, rejectedItems)`, `markAssessed(orderId,
   deliveryIdentifier, lineId)` and the two `returnItems(orderId, event, returnedItems)` overloads. Each loads the
   stored order, calls the `Order` method of the same name and stores the result, which it returns; a refusal leaves
   the stored order alone, as `process` does. Rejected over a general `save(Order)`: that would let a caller store an
   opened order changed in any way, skipping the event trail (§9.13). An extension: the book's OrderManager (§9.10)
   lists no such operations.
2. **Party preferences are one JSON column.** `V5__party_preferences.sql` adds a nullable `preferences` clob to
   `party`, holding each preference's type (name, description, options, thing), chosen option and weight. Null and
   an empty list both read back as no preferences. Customers' own preferences stay unstored: the app stores no
   `Customer` at all.
3. **Services are stored beside goods; capacity managers are named beans.** `V6__service_inventory.sql` adds to
   `inventory_entry` a nullable `service_type` (JSON, set only for a service entry) and `capacity_manager` (a name),
   and to `inventory_stock` a nullable `service_instance` (JSON: the delivery's status and schedule). A
   `CapacityManagers` component holds the app's `CapacityManager` beans by bean name. An entry whose capacity manager
   isn't one of them is refused with `IllegalArgumentException`; a stored name no longer registered fails on read
   with `IllegalStateException`. `JpaInventory` then behaves as `InMemoryInventory` does for services, checked by
   rerunning the library's `ServiceInventoryTest` cases against it.

## Tasks

- [x] 1: `OrderManager` after-the-fact methods, in `InMemoryOrderManager` and `JpaOrderManager`, with tests in
      `OrderManagerTest` and `JpaOrderManagerTest`
- [x] 2: party preferences in the Spring app: migration, `PartyMapper`, round-trip tests
- [x] 3: services in `JpaInventory`: migration, JSON for service types and instances, `CapacityManagers`, the
      service cases against the database
- [x] 4: `./gradlew build` green (coverage floors held); ROADMAP updated

## As built

- `./gradlew build` green: 917 tests (library 634, Spring app 281, terminal story 2), coverage floors held.
- Decision 3 deviation: `service_instance` holds the delivery's whole service type as well as its status and times,
  since a delivery may carry a different version of its type (service types are equal by identifier only) and the
  in-memory inventory keeps it. V6 also adds `ck_inventory_entry_capacity_manager`: only a service entry names one.
- Known gaps, in `JpaInventory`'s javadoc: the service queries and a service's `numberAvailable` filter in Java;
  `updateServiceInstance` keeps the product instance the delivery was stocked with.
- The 18 leftover agent worktrees under `.claude/worktrees` (all clean and merged) were removed with their branches.
