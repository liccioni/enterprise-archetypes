# Phase 16: Goods inventory, tied to orders (#24)

## Why

The standing rule is that every library feature is shown through the Spring app. The goods half of the inventory
archetype (ch 8, §8.2–8.5, §8.8–8.9) already has JPA storage (`JpaInventory`, Flyway V3), but nothing in the app
reads or writes it: no API, no screen, no demo data, no journey. The user chose to show it the way a business would
use it: **tied to the order flow**, so opening a sales order reserves stock, despatching delivers it, and the restock
rule says when to raise a purchase order. Service inventory (§8.6–8.7) is split out to Phase 16b (#72).

## Goals

- Stock of a product is shown and can be added to: available, reserved and on order, with the serial numbers of the
  instances in stock.
- Sales orders reserve stock when they are opened, wait on the waiting list when there isn't enough, deliver the
  reservation when despatched and release it when cancelled.
- Purchase orders for a stocked product count as "on order" until received; receiving one adds its instances to stock
  and serves the waiting list.
- The restock policy says when a product needs restocking, and the back office shows it.
- **Two wirings, one behaviour:** the stock step runs either as a direct call after each order event or from a
  Spring application event, chosen at startup by `archetypes.inventory.wiring=direct|events` (default `direct`).
  The footer shows the active mode.

## Non-goals

- No change to the library (`archetypes/`). Everything is app-level.
- No service inventory, capacity managers or bookable periods (Phase 16b).
- No runtime toggle or settings screen for the wiring.
- No new order events beyond **receipt** (the rest stay with Phase 17, #25).
- Products without an inventory entry are not stock-tracked: their orders behave exactly as today. This keeps the
  existing widget-sale journey, which lists its own WIDGET-1 without an entry, unchanged.

## Anti-goals

- The two wirings behaving differently in any observable way.
- An order event that half-succeeds: the order changes but stock doesn't (or the reverse).
- Breaking any existing screen, test or Cucumber journey.

## Approaches

- **A · A stock step called directly (chosen, as `direct`).** A Spring service, `OrderStock`, called by
  `OrderController` after the order manager processes an event (and after a new order is added).
- **B · Spring application events (chosen, as `events`).** The controller publishes an `OrderEventProcessed`
  application event; a listener calls the same `OrderStock`. Synchronous and in the same transaction, so the
  behaviour matches A exactly.
- **C · Inside the library.** Ruled out: the library stays as it is.

The user asked for both A and B behind a startup setting, so the demo shows two integration styles over one rule set.

## Behaviour

Stock-tracked means the product type has an `InventoryEntry`. Quantities below count only lines whose product type
is stock-tracked; an order may mix tracked and untracked lines.

- **Sales order opened** (`OPEN`): one reservation request per stock-tracked product on the order, numbered with the
  sum of that product's line quantities. The reservation id is derived from the order id and product id. Requester:
  the order's purchaser (fall back to the order initiator). Receivers: the order receiver, else the purchaser.
  Outcome: reserved, or put on the waiting list.
- **Sales order despatched** (`DESPATCH`): each of its reservations is fulfilled, so its instances leave stock. If any
  of its requests is still on the waiting list, the despatch is refused with a 409 ("waiting for stock") and nothing
  changes, neither the order nor the stock. A despatch must include every stock-tracked line in full (the library
  fulfils a whole reservation at once); a partial despatch of a stock-tracked line is a 409. Untracked lines may still
  be despatched in parts, as today.
- **Sales order cancelled** (`CANCEL`): its reservations are cancelled, or withdrawn from the waiting list. If the
  cancellation policy forbids it, the cancel is refused with a 409 and nothing changes. The app supplies the fact
  `paid` (true once the order has an accepted payment) in the cancellation context.
- **Sales order closed** (`CLOSE`) while it still holds a reservation or waits for stock: refused with a 409
  ("despatch or cancel it first"), so stock is never held by a closed order.
- **Purchase order added** with at least one stock-tracked line: registered with `Inventory.addPurchaseOrder` when it
  is added (the library counts it as on order once the order is OPEN, and only its stock-tracked lines). A purchase
  order with no tracked line is not registered.
- **Purchase order received** (new `RECEIPT` event): the library's `ReceiptEvent` for every outstanding line in full,
  with `Authorization.NONE` and a generated delivery id. The order stays OPEN; the existing Close action closes it. For each
  stock-tracked line, that many new product instances are added to stock, with serial numbers continuing the
  product's sequence (e.g. `WIDGET-1-0021`). Adding stock serves the waiting list (`JpaInventory` already does).
- **Restock:** `Inventory.needsRestock` with the entry's restock policy and the order manager. The rule language has
  no arithmetic and the inventory reserves the names of the facts it supplies, so the app passes one caller fact,
  `cover` = available + on order, and the restock rule is `cover < reorderLevel`.

Atomicity: the order event and the stock step run in one transaction owned by the app (the controller or `OrderStock`
is `@Transactional`); a refused stock step rolls the order event back. A refused stock step is a
`RuleViolationException`, which the app already maps to 409.

The order view's "fulfilled" state is derived from the order's despatch events, since a fulfilled reservation is
removed from the inventory.

## API (app-level)

- `PUT /api/products/{id}/inventory`: start tracking a product's stock, with optional policies given as rule text
  (an availability rule, a cancellation rule, and a restock rule with its context such as `reorderLevel`). Needed
  because the Cucumber journeys start from an empty database with no seeders; the back office doesn't call it.
  409 if the product is already tracked.
- `GET /api/products/{id}/stock`: whether the product is stock-tracked, available, reserved and on-order counts,
  whether it needs restocking (with the reorder level from the restock context), the serial numbers in stock with
  their status, and the waiting list (order, requester, number, received).
- `POST /api/products/{id}/stock`: add N instances (serials generated as above). 404 for a product with no entry.
- `GET /api/orders/{id}` gains a `stock` part for sales orders: per product, reserved serials, or the request's
  position on the waiting list, or fulfilled/cancelled.
- `POST /api/orders/{id}/events` accepts `{"type": "RECEIPT"}` on purchase orders (receives every outstanding line in
  full).
- `GET /api/about` gains `inventoryWiring` (`direct` or `events`).

## Back office

- **Product page:** a Stock card (counts, a restock warning naming the reorder level, an "Add stock" form, the
  waiting list, and the serials in stock). Hidden for untracked products.
- **Order page:** a Stock panel on sales orders (reserved serials, or "On the waiting list (2nd)"; Despatch disabled
  with that reason while waiting). A "Receive" button on open purchase orders.
- **Overview:** a "Needs restock" tile, shown only when at least one product needs restocking, linking to it.
- **Footer:** the version line adds the wiring, e.g. `v0.8.0 · 64df25b · stock wiring: direct`.

## Demo data (a new runner, gated by `archetypes.widget-sale.enabled` like the others)

- An inventory entry for WIDGET-1: 20 instances in stock (`WIDGET-1-0001` … `0020`).
- Availability policy: none (anyone may reserve).
- Cancellation policy: allowed only until the order is paid; the rule is `NOT paid`. (A despatched order can't be
  cancelled anyway, because its reservation is already fulfilled.)
- Restock policy: `cover < reorderLevel`, with `reorderLevel = 25` in the restock context and `cover` supplied by the
  app as above.
- One open purchase order for 10 Widgets, not yet received, bought by Acme from a seeded supplier organization
  (builder's call on its name). The stock instances and the purchase order are stamped with the runner's start time. With 20 available and 10 on order,
  the Widget does not need restocking at start. A sales order for 6 tips it into "needs restock" (14 + 10 < 25),
  which is the story the demo tells. The demo user places that order; the runner doesn't.
- The existing seeded sales order (Bob's, closed) stays as it is and does not touch stock.

## Testing

- The order-and-stock API tests run in **both** wirings (parameterised or two Spring contexts) and must pass the same.
- A Cucumber journey `journey/stock.feature` over the API: list stock, order more than is available (waiting list),
  despatch refused, receive the purchase order (served), despatch, restock flag.
- Web tests for the Stock card, the order Stock panel and the footer mode.

## Calls made after the builder check

My calls, not the user's, recorded so they can be checked: the `cover` fact for restock; whole-line despatch for
stock-tracked lines; CLOSE refused while stock is held; `NOT paid` as the cancellation rule instead of "before
despatch" (which could never bite); purchase orders registered when added; receipt with `Authorization.NONE`;
"fulfilled" derived from despatch events; the app owns the transaction. Amending order lines stays out of scope
(the app has no amend event; Phase 17).

## Left to the builder

- Names of classes, views and request records; where `OrderStock` lives.
- How the two wirings are selected (`@ConditionalOnProperty`, or a strategy bean).
- Exact shape of the JSON views, as long as they carry what the API section lists.
- How serial sequences are found (e.g. the highest existing number for the product, plus one).
- The Flyway migration, if any new table is needed. Prefer none.
