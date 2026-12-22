# Phase 7i: Services and Their Delivery Lifecycle Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Services as a kind of product (§7.25–7.26, Figure 7.24, Tables 7.11–7.12): a service type is a product
type with an optional period of operation, and a service instance is one delivery of it, with scheduled and actual
start and end times and a delivery status that moves through the lifecycle of Figure 7.25 (scheduled, possibly
rescheduled, then executing and completed, or cancelled from either of the first two).

**Why next:** #6 in the agreed order of extras; 7j (service inventory and the capacity manager, §8.6–8.7) needs it.

**Architecture:** In `dev.archetypes.product`: an enum `ServiceDeliveryStatus`, a record `ServiceType(type,
periodOfOperation)` wrapping a `ProductType`, and a record `ServiceInstance(serviceType, instance, status,
scheduledStart, scheduledEnd, start, end)` wrapping a `ProductInstance`, whose lifecycle operations return new
copies.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 5b plan for product types and
instances; 7h plan Decision 1 for composition over subclassing. Book: ch 7 §7.9 (serial numbers of services),
§7.25–7.26; Figure 7.24, Tables 7.11–7.12 and Figure 7.25 are images (`graphics/07fig24.gif`,
`graphics/07tab11.jpg`, `graphics/07tab12.jpg`, `graphics/07fig25.gif`). Read ahead for 7j: ch 8 §8.6–8.7,
Figure 8.6 (`graphics/08fig06.gif`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold. No new package dependencies: `product` already uses
  `common`.
- **Git:** branch `phase-7i-services` from `main` once 7h lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Composition, not subclassing**, as 7h decided: `ServiceType(ProductType type, ValidityPeriod
   periodOfOperation)` and `ServiceInstance(ServiceType serviceType, ProductInstance instance, ...)`. A service
   type equals another with the same product identifier (as `ProductType` does), whatever its period.
2. **The period of operation is one `ValidityPeriod`** (spec §5.1), not Table 7.11's start/end pair; both ends are
   optional, as the table's are, and null means `ALWAYS`. `ServiceType.isAvailableAt(instant)` answers it.
3. **The four statuses are an enum**, `ServiceDeliveryStatus` (Table 7.12), with `isFinal()` true for
   COMPLETED and CANCELLED, the two states Figure 7.25 ends in.
4. **A service instance needs a serial number:** §7.9 says a service's serial number identifies one delivery,
   and an instance whose status changes needs an identity to stay the same thing across copies. So the
   wrapped instance's serial number is required (IAE §7.26), and `ServiceInstance` equals another with the same
   serial number, as `Batch` does with its identifier. The wrapped instance is of the service type's product type
   (IAE §7.26).
5. **Actual start and end follow the status**, since the diagram's mandatory start and end can't exist before
   delivery begins: SCHEDULED has neither; EXECUTING has a start only; COMPLETED has both; CANCELLED has both
   (cancelled while executing, the end is when it stopped) or neither (cancelled before it began). An end is never
   before its start, and a scheduled end is after the scheduled start when both are given. Any other mix is IAE
   §7.26, so a record rebuilt from stored fields is still a valid one.
6. **Lifecycle operations follow Figure 7.25** and return copies: `ServiceInstance.schedule(...)` creates a
   SCHEDULED instance; `reschedule(start, end)` only from SCHEDULED; `execute(at)` SCHEDULED → EXECUTING;
   `complete(at)` EXECUTING → COMPLETED; `cancel(at)` from SCHEDULED or EXECUTING. Any other transition is a
   `RuleViolationException` citing §7.26, as `Order` does for its lifecycle (§9.12). Scheduled times stay optional
   (walk-ins, §8.6), and are kept after execution for performance monitoring.
7. **Scheduling respects the period of operation** (an extension: Table 7.11 only says the type is available over
   it): `schedule` and `reschedule` with a scheduled start outside the type's period, or a scheduled end past its
   end, are IAE §7.26. The period is the date range over which the type is offered, not daily opening hours.
   Executing isn't checked, so a delivery booked earlier can still be made once the service is no longer, or not
   yet, offered; nor is the constructor, so stored records can always be rebuilt. `reschedule(null, null)` clears
   the slot on purpose (a booking without a set time).
8. **Kept clean for 7j:** `ServiceInstance` exposes `serialNumber()`, `status()` and its scheduled times plainly,
   so a `ServiceInventoryEntry` can select instances by period and a `CapacityManager` can release them.
9. **Not in this phase:** `ServiceInventoryEntry` and `CapacityManager` (7j); the parties a service is delivered to
   (they come through orders and reservations, not the diagram); performance-monitoring measures such as lateness;
   catalog entries for services; storing services in the Spring app; recording when a scheduled booking was
   cancelled (only a delivery cancelled while executing gets an end); matching walk-ins with no scheduled times
   in a period query (7j's `getProductInstances(start, end)` will need a rule for them).

## Review Focus

1. An instance of another product type, or without a serial number → IAE §7.26.
2. Each status with the wrong mix of actual start and end, or an end before its start → IAE §7.26.
3. Every transition Figure 7.25 doesn't draw (reschedule after SCHEDULED, execute twice, complete from
   SCHEDULED, anything from a final state) → `RuleViolationException` §7.26.
4. Scheduling outside the period of operation → IAE; executing outside it is allowed.
5. Equality by serial number survives every transition.

### Task 1: ServiceDeliveryStatus and ServiceType
- [x] Failing tests (`product/ServiceTypeTest.java`) for Decisions 1–3, then implement.

### Task 2: ServiceInstance and its invariants
- [x] Failing tests (`product/ServiceInstanceTest.java`) for Decisions 4–5, then implement.

### Task 3: The delivery lifecycle
- [x] Failing tests (`product/ServiceInstanceTest.java`) for Decisions 6–7, then implement. `./gradlew build`
      green, coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7i on `ROADMAP.md`; ask before committing.
