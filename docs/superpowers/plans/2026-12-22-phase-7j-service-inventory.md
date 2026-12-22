# Phase 7j: Service Inventory and the Capacity Manager Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The service side of inventory (§8.6–8.7, Figure 8.6): an inventory entry for a service type that holds
service instances (scheduled slots, each with its delivery status), answers which of them fall in a period (the
book's `getProductInstances(start, end)`), and may have a CapacityManager that decides which slots are released
for sale at a given time, e.g. an airline withholding seats until close to departure (§8.7, Tables 8.4–8.5).

**Why next:** follows 7i (services) and 7m (the goods side of inventory entries, §8.5); it's the last part of the
inventory chapter's entry model.

**Architecture:** In `dev.archetypes.inventory`: a functional interface `CapacityManager`, and a record
`ServiceInventoryEntry(serviceType, availabilityPolicy, cancellationPolicy, capacityManager)` whose `entry()` is
the plain `InventoryEntry` it is. `Inventory` gains `addServiceInventoryEntry`, `findServiceInventoryEntry`,
`addServiceInstance`, `updateServiceInstance`, `findServiceInstance`, `serviceInstances(product)`,
`serviceInstances(product, period)` and `availableServiceInstances(product, period, at)`, implemented in
`InMemoryInventory`, which keeps the current `ServiceInstance` of every service it stocks beside the wrapped
`ProductInstance` and lets the capacity manager filter what reservations may take.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.1 (composition over subclassing; a small
interface where the book expects business-supplied behaviour). Phase 5c plan for inventory and reservations; 7i
plan (services, especially its "Not in this phase"); 7m plan (entry policies). Book: ch 8 §8.4, §8.6–8.9;
Figure 8.6 is `graphics/08fig06.gif`, Tables 8.4–8.5 are `graphics/08tab04.jpg` and `graphics/08tab05.jpg`.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold. No new package dependencies: `inventory` already uses
  `product` and `rule`.
- Existing `Inventory` callers (tests, `example-terminal`'s `Story`) compile unchanged.
- **Git:** branch `phase-7j-service-inventory`, from `main`. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **One inventory, services kept beside their product instances; neither a separate store nor a generic
   `Inventory`.** §8.4 has one Inventory whose reservations resolve to product or service instances, so a
   separate service store would duplicate the reservation and waiting-list machinery and split one inventory in
   two; a generic `Inventory<I>` would break every caller and still need a second instance for goods.
   Instead `InMemoryInventory` stocks a service's wrapped `ProductInstance` as before (so reservations,
   `productInstances`, `reservationStatus` and the waiting list work unchanged) and also keeps the current
   `ServiceInstance` under the same serial number, so the delivery status and scheduled times are never lost.
   Reservations still hold serial numbers; `findServiceInstance(serial)` gives the delivery.
2. **`ServiceInventoryEntry` is composition, not a subtype** (7h/7i Decision 1; `InventoryEntry` is a record). It
   holds a `ServiceType` (not just a `ProductType`), the two reservation policies and a nullable
   `CapacityManager` (Figure 8.6's 0..1); `entry()` gives the `InventoryEntry` it is, with no restock policy,
   since a RestockPolicy belongs to goods entries (Figure 8.5). `findInventoryEntry` still finds it as that plain
   entry; `findServiceInventoryEntry` gives the service view.
3. **An entry's kind is fixed:** `addInventoryEntry` for a type that has a service entry, `addServiceInventoryEntry`
   for a type that has a goods entry, `addProductInstance` of a service type's instance, and `addServiceInstance`
   of a type with a goods entry are IAE (§8.6), since otherwise a service could be stocked without its status.
   Adding a service entry again replaces its service type, policies and capacity manager, keeping its stock;
   `addServiceInstance` with no entry creates a service entry with no policies (Table 8.2's add).
4. **What goes into stock is a SCHEDULED delivery** (Figure 7.25's initial state): `addServiceInstance` of any
   other status is IAE (§8.6). A walk-in (§8.6) is a delivery scheduled with no times and added on the spot.
5. **The inventory's copy is updated, not mutated:** `updateServiceInstance(copy)` replaces the stored delivery with
   the same serial number after the caller runs a 7i lifecycle operation. No such delivery in stock is
   `NoSuchElementException`; a copy of another service type is IAE; a status Figure 7.25 can't reach from the
   stored one (anything after a final status, EXECUTING back to SCHEDULED) is `RuleViolationException` §7.26.
   Taking a delivery out of stock (`removeProductInstance`, `fulfilReservation`) drops its record.
6. **Only a SCHEDULED delivery can be reserved:** one executing, completed or cancelled stays in stock (it's still
   held, and reservations on it stay) but isn't available. `numberAvailable` counts unreserved SCHEDULED
   deliveries for a service type, without consulting the capacity manager (it has no time to ask about).
7. **`CapacityManager.releaseServiceInstance(serviceInstance, at)`**: the book's operation plus the time of asking,
   since capacity management constrains capacity as a function of time (§8.7). The library ships only the
   interface (§8.7: "really just an interface"; §5.1); the airline example is a test. When serving reservations
   the inventory takes only deliveries the manager releases at the reservation's time; no manager releases every
   scheduled delivery. A request the manager holds back waits on the waiting list like any other.
8. **The period query** `serviceInstances(product, period)` (the book's `getProductInstances(start, end)`, taking a
   `ValidityPeriod` as `findReservations` does) returns the deliveries in stock whose time overlaps the period,
   oldest arrival first. Rule for a delivery's time, settling 7i's walk-in note: its scheduled slot when it has
   both scheduled times; the one scheduled time (an instant) when it has one; otherwise its actual times, from
   start to end, or from start on if still executing; a walk-in with no scheduled times that hasn't started has
   no time and matches no period, and is listed by `serviceInstances(product)`.
   `availableServiceInstances(product, period, at)` narrows that to the unreserved SCHEDULED deliveries the
   manager releases at `at`: the slots on sale.
9. **Not in this phase:** reserving a particular slot (requests still take any available instance, oldest arrival
   first, as §8.9's `getAnyProductInstance`); serving the waiting list when time passes with no other event (it's
   still tried on add and cancel only); rule-based or quota capacity managers in the library (a host implements
   the interface, and may capture the inventory to count what's reserved); capacity measures such as
   person-hours (§8.7) and resource allocation; checking the period of operation when reserving; services in the
   Spring app.

## Review Focus

1. Status is never lost: every path that stocks a service keeps its `ServiceInstance`, every path that unstocks
   it drops it, and no service type can be stocked through `addProductInstance`.
2. Executing, completed and cancelled deliveries are never reserved, including from the waiting list.
3. The capacity manager is asked at the reservation's time, also when the waiting list is served.
4. The period query's rule for walk-ins and one-sided slots; the end of a period is exclusive.
5. Existing goods behaviour and callers unchanged.

### Task 1: ServiceInventoryEntry, CapacityManager and entry kinds
- [x] Failing tests (`inventory/ServiceInventoryTest.java`) for Decisions 2–3, then implement.

### Task 2: Stocking and updating deliveries
- [x] Failing tests (`inventory/ServiceInventoryTest.java`) for Decisions 1, 4–6, then implement.

### Task 3: Period query and capacity management
- [x] Failing tests (`inventory/ServiceInventoryTest.java`) for Decisions 7–8, including the airline example of
      §8.7, then implement. `./gradlew build` green, coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7j on `ROADMAP.md`; ask before committing.
