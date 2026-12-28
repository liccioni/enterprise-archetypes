# Phase 17: The rest of the order events (#25)

## Why

Every library feature should show through the Spring app. The order archetype (ch 9) has more than the demo's
open → despatch → pay → close lifecycle. The library also covers amendments to lines, parties and terms, discounts,
invoices, payments and refunds on both sides, and the after-the-fact corrections: rejected items, assessed deliveries
and returned items. JPA already stores every one of these (`OrderEventsJson`). What's missing is the API, the order
page and a journey. Without them an order can't be corrected once it's open, and its audit trail (§9.10) can't be
seen.

## Goals

- **Every order event can be sent through the API**: the six already there, plus amend line, amend party, amend
  terms, discount, invoice, make payment, make refund and accept refund.
- **The after-the-fact corrections** (reject items, mark a delivery assessed, return items) have their own endpoints,
  since the library treats them as rewrites of an earlier event rather than as new events.
- **The order view shows the trail and the money:** a history of the order's events in order, each with a one-line
  summary, plus discounts in force, the discounted total, the amount invoiced and the terms and conditions.
- **The order page** can take each of these actions where the library allows it, and shows the history.
- **Stock stays right:** amending a stock-tracked line of an order that still holds stock is refused (409, "release
  its stock first"). Without that, the reservation would no longer match the line.

## Non-goals

- No change to the library (`archetypes/`).
- No signatures. Every event is unsigned, except a discount, which needs a `dateAuthorized` and gets the moment it
  is sent.
- No discount types or eligibility rules (`DiscountTypes`). Discounts are entered by hand. Offering discounts by
  rule is a natural later extra and could reuse the rule playground.
- No charge lines or sales tax policies. They aren't order events.
- No editing of past events beyond the three corrections the library offers.

## Anti-goals

- An amendment that leaves stock and the order disagreeing.
- The history showing anything the library's trail doesn't hold. It is read from `order.events()`, never kept apart.
- Breaking the existing lifecycle actions, the widget sale journey or `stock.feature`.

## Approaches

- **A · Grow `NewOrderEvent` with more types, and add a corrections controller (chosen).** This keeps one events
  endpoint for real events, in line with the library's `OrderManager.process`. The three corrections are separate
  endpoints because they map to separate `OrderManager` methods.
- **B · One endpoint per event type** (`/discounts`, `/invoices`…). That reads more RESTfully, but it scatters what
  the library treats as one trail and duplicates the stock trigger plumbing. Ruled out.
- **C · Generic JSON pass-through of library events.** That would expose library JSON shapes as API and make the
  client build authorizations and line copies. Ruled out.

## Behaviour (API)

`POST /api/orders/{id}/events` accepts these new `type`s:

- `AMEND_LINE`: `{target?, newLine?: {productType, quantity, taxes}, reason?}`. With a target and a line, the line
  replaces the target and keeps its identifier, so the target's history stays. A line alone is added, with the next
  free numeric identifier. A target alone is deleted. Prices come from the catalogue, as when an order is created.
  Neither a target nor a line is a 400.
- `AMEND_PARTY`: `{role, party?, line?, reason?}`. `party` is a party id, summarised as at order creation; leaving
  it out deletes the role. The receiver roles (`ORDER_RECEIVER`, `ORDER_LINE_RECEIVER`, which needs `line`) take a
  delivery receiver.
- `AMEND_TERMS`: `{terms?, reason?}`. Leaving out the terms deletes them.
- `DISCOUNT`: `{discounts: [{kind: PERCENTAGE|MONETARY, percentage? | amount?, currency?, reason}], add?}`, where
  `add` defaults to true. `add: false` withdraws every discount. The authorization is unsigned, dated now.
- `INVOICE`: `{amount, currency, due?, line?, invoiceIdentifier?}`. The identifier defaults to `INV-<n>`.
- `MAKE_PAYMENT` (purchase orders), `MAKE_REFUND` (sales orders) and `ACCEPT_REFUND` (purchase orders) each take
  `{amount, currency, line?, invoiceIdentifier?}`. A refund also works once the order is cancelled, which is library
  behaviour.
- The library's own refusals keep their mapping: `RuleViolationException` → 409, `IllegalArgumentException` → 400.

Corrections:

- `POST /api/orders/{id}/rejections`: `{event, line, count, reason?}`. Rejects `count` items on a line of the
  despatch or delivery whose identifier is `event`.
- `POST /api/orders/{id}/assessments`: `{event, line}`. Marks a delivery's line assessed.
- `POST /api/orders/{id}/returns`: `{event, items: [{line, reason?}]}`. `event` is the index in the history of a
  cancellation or a line amendment. Anything else at that index is a 400; an index out of range is a 404.

`OrderView` gains:

- `discounts`: each discount in force as `{kind, percentage | amount, reason}`;
- `discountedTotal`, `amountInvoiced` and `termsAndConditions`;
- `history`: `[{index, type, summary, identifier?}]`, one entry per event in trail order. `type` is the library
  class name without "Event", e.g. "AmendOrderLine". `summary` is short English, e.g. "Line 2 changed to 5 ×
  Gadget", "10% off (loyal customer)", "Invoice INV-1 for £12.00, due 31 Jan 2027", "2 items rejected on D-1 line
  1". `identifier` is the despatch, delivery or invoice id where there is one.

Stock: `OrderStock` gains an `AmendOrderLineEvent` case. If the target's or the new line's product is stock-tracked
and the order holds stock of it (reserved or waiting), the event is refused with 409 "release its stock first".
Otherwise stock is untouched. Amending a tracked line before opening, or after the stock was delivered or released,
is fine.

## Back office (order page)

- A **History** card lists the trail as a timeline of summaries. A despatch or delivery entry offers **Reject
  items**, a delivery entry offers **Mark assessed**, and a cancellation or line-amendment entry offers **Return
  items**, each as a small inline form.
- **Lines:** while the order is open, each line has **Change** (quantity) and **Remove**, and there is **Add a line**
  (product and quantity).
- **Parties:** while the order is open, each role has **Change** (pick a party) and **Remove**.
- **Terms:** an editable text with **Save**.
- **Money:** a **Discount** form (percentage or amount, reason), **Withdraw discounts** when any are in force,
  **Invoice**, and on a sales order **Refund**. A purchase order gets **Pay** and **Accept refund**. Totals show the
  discounted total and the amount invoiced next to the amount paid and the balance.
- Actions the library would refuse for the order's status are left out, as the lifecycle actions are now.

## Demo data

`WidgetSaleRunner` keeps its story. A new `OrderEventsRunner` (`@Order(6)`, same gating, `@Transactional`) adds one
open sales order from Bob for 3 × WIDGET-1 that shows the new events: a 10% loyal-customer discount, an invoice, the
terms "Payment within 30 days", and the line amended from 3 to 4. WIDGET-1 is stock-tracked, so this order is
amended before it is opened, which the stock rule allows. It is then opened.

## Testing

- **Spring:** `OrderEventsApiTest` covers each new type's happy path and refusals, and the history summaries.
  `OrderCorrectionsApiTest` covers rejections, assessments and returns, including bad event, index and line.
  `OrderStockApiTest` gains amending a held tracked line (409, rolled back) and amending a released one (fine). There
  are also a runner test and `SchemaMigrationTest`, unchanged since no migration is expected.
- **Web:** `HistoryCard`, the line, party and terms editors, the money forms and `lifecycle` tests.
- **Cucumber:** `journey/order-events.feature`:
  - a discount lowers the balance and is then withdrawn;
  - a line is amended, and the history shows it;
  - an invoice is raised, then paid;
  - a cancelled sales order is refunded;
  - items on a despatch are rejected, and returns are recorded after a cancellation;
  - a purchase order is paid and refunded.
- The JaCoCo floors hold.

## Calls made (hands-off; the user can overrule)

- Corrections get their own endpoints; real events share the events endpoint.
- A return names its cancellation or amendment by history index, since those events have no identifier.
- Amending a stock-tracked line is refused while stock is held, rather than re-reserving. Re-reserving would need
  partial reservation changes the library doesn't offer.
- Discounts are entered by hand. Rule-based discount types are out of scope.
- A new line gets the next free numeric id, so line ids stay readable ("1", "2", "3").

## Left to the builder

- Exact summary wording, within the examples' style.
- The page layout of the new forms: inline in their cards, following the clean-and-light style.
