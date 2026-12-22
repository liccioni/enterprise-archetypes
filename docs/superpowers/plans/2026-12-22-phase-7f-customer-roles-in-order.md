# Phase 7f: Customer Roles within an Order Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Finish the order's party roles (§9.6, Table 9.7) as chapter 6 points to them (§6 notes that a customer
takes different roles within the order process): each role is a buying or a selling role; an order can say which
roles a party plays in it; and an order can't be opened with the same party on both sides.

**Why next:** #3 in the agreed order of extras, and the last order-side one before the Product extras.

**Architecture:** In `dev.archetypes.order`: a new enum `OrderSide { BUYING, SELLING }`,
`PartySummaryRoleInOrder.side()`, `Order.rolesOf(PartyIdentifier)`, and a check when the order is opened.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Phase 5c plan for the roles as built. Book:
ch 9 §9.6 and Table 9.7 (an image, `graphics/09tab07.jpg`); ch 6's pointer to §9.6.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold.
- **Git:** branch `phase-7f-order-roles` from `main` at `63ca90e`. Never commit unless the user asks in that moment.

## Decisions this plan makes (Claude's calls)

1. **Sides follow Table 9.7:** buying is ORDER_INITIATOR, PURCHASER, ORDER_RECEIVER and ORDER_LINE_RECEIVER;
   selling is VENDOR, SALES_AGENT and PAYMENT_RECEIVER.
2. **No buying from yourself, checked when the order is opened (§9.12's completeness check).** The book says it is
   hard to see when one party on both sides would make sense, so an order whose buying and selling roles share a
   party identifier can't be opened: `RuleViolationException` citing §9.6. Summaries without an identifier (a
   walk-in) can't be matched and are skipped. Amendments once open are checked the same way, since an amended
   order is still an order.
3. **`rolesOf(PartyIdentifier)`** gives every role the party plays, receivers on the order and on its lines
   included, matched by the summary's identifier as `OrderManager.findOrders` already matches.
4. **Not in this phase:** a link from CRM's `Customer` to orders; `findOrders` already finds a customer's orders
   by role, and `rolesOf` answers what they did in one.

## Review Focus

1. Each of the seven roles has the side Table 9.7 gives it. Pinned in Task 1.
2. The same party as purchaser and vendor, or as line receiver and sales agent → can't open; an amendment that
   puts a party on both sides → refused. Pinned in Task 2.
3. Walk-in summaries with no identifier never trip the check.
4. Existing orders in the tests, stories and Spring fixtures still open.

### Task 1: OrderSide and role sides
- [ ] Failing tests in `order/PartySummaryRoleInOrderTest.java`, then implement.

### Task 2: rolesOf and the both-sides check
- [ ] Failing tests in `order/OrderRolesTest.java`, then implement. `./gradlew build` green.

### Task 3: Close out
- [ ] Independent review; tick 7f on `ROADMAP.md`; ask before committing.
