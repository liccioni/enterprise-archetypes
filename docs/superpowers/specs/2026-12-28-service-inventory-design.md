# Phase 16b: Service inventory and capacity (#72)

## Why

The standing rule is that every library feature is shown through the Spring app. Phase 16 showed the goods half of
the inventory archetype. The service half (§8.6–8.7) already has JPA storage (`JpaInventory`, Flyway V6, and
`CapacityManagers`, which stores a capacity manager as a bean name), but the app never uses it: no API, screen, demo
data or journey. This phase shows it the way a small business would use it. Acme sells widget installation as
**bookable slots**, and it holds later slots back until they are near.

## Goals

- A product can be tracked as a **service**: it gets a service inventory entry with an optional period of operation,
  a cancellation rule and a **capacity manager** chosen from the app's beans.
- The back office can **schedule slots**, which are deliveries with a scheduled start and end, and list them. Each
  slot shows its lifecycle status, whether it is booked and by which order, and whether it is on sale now.
- The capacity manager decides which unbooked slots are **on sale**. The demo's manager puts a slot on sale only
  once its start is within 14 days, so the screen shows slots held back as well as slots on sale.
- **Orders book slots through the same path as goods.** Opening a sales order for N of a tracked service reserves
  N slots on sale, taking them in the order they were scheduled (the library's oldest-arrival-first rule). If there aren't enough, the order joins the waiting list. Scheduling more slots
  serves the waiting list, despatching delivers the booking, cancelling releases it under the cancellation rule, and
  closing is refused while the order still holds a booking. All of it reuses Phase 16's `OrderStock` and both
  wirings.
- Slots can be **rescheduled, started, completed and cancelled** (§7.26, `updateServiceInstance`).

## Non-goals

- No change to the library (`archetypes/`).
- **Picking a specific slot.** The library's reservation request names a product and a number, not a slot, and it
  takes the slots that can be reserved in the order they went into stock. Choosing a slot would mean changing the library, so it is left out.
  The order page shows which slots were booked.
- No calendar widget. Slots are listed in a table.
- No new order events (Phase 17, #25).
- No user-defined capacity managers. They are beans chosen by name, because a capacity manager is behaviour.

## Anti-goals

- Goods behaviour changing in any way. Phase 16's tests and `stock.feature` must pass unchanged.
- The two wirings behaving differently for services.
- A slot on sale in one view and held back in another at the same moment. Every view asks the library with the same
  instant.

## Approaches

- **A · Services through `OrderStock` (chosen).** `findInventoryEntry` already returns service entries, and
  `makeReservation` already treats a service's stock as its scheduled, released slots. Tracking a service and
  scheduling slots is therefore all that's new; booking, the waiting list, cancelling and closing come for free and
  keep one rule set across goods and services.
- **B · A separate booking API** (`POST /api/products/{id}/bookings`), outside orders. It would show
  `makeReservation` with no order, but it duplicates Phase 16's flow and needs its own requester and receiver forms.
  Ruled out to keep one path.
- **C · Slot choice in the library.** Ruled out: the library stays as it is.

## Behaviour

- **Tracking a service:** `PUT /api/products/{id}/service-inventory` builds a `ServiceType` from the catalogue's
  product type and the given period of operation (`null` means always), then adds a `ServiceInventoryEntry` with the
  cancellation rule and the named capacity manager. The response is 409 if the product already has an entry of
  either kind, and 400 for an unknown capacity manager name.
- **Capacity managers:** `GET /api/capacity-managers` lists the beans as `{name, description}`. The demo registers
  one, `twoWeeksAhead`, which releases a slot when `scheduledStart − at ≤ 14 days`. The description is copy for the UI.
- **Scheduling slots:** `POST /api/products/{id}/slots` takes `{start, minutes, count, everyMinutes}`, with count
  1–200, minutes 1–1440 and everyMinutes ≥ minutes (default = minutes). It adds `count` slots of `minutes` each,
  starting at `start`, one every `everyMinutes`. Slots are numbered like goods (`<product>-0001`…), continuing the
  `serial_number_high_water` sequence. Each one is `ServiceInstance.schedule(...)` put in stock with
  `addServiceInstance`, which serves the waiting list. The response is 404 if the product isn't tracked as a service,
  and 400 if a slot falls outside the period of operation.
- **Listing slots:** `GET /api/products/{id}/slots?from&to` (default: now to now + 28 days) uses
  `serviceInstances(product, period)`. Each slot carries serial, scheduledStart, scheduledEnd, status, start, end and
  `booking` (`{reservationId, orderId}` or null). It also carries `onSale`: true if the slot is in
  `availableServiceInstances(product, period, now)`.
- **Slot events:** `POST /api/products/{id}/slots/{serial}/events` takes `{type: RESCHEDULE, start, end}`,
  `{type: START}`, `{type: COMPLETE}` or `{type: CANCEL}`. Each applies the `ServiceInstance` lifecycle method at now
  and stores the result with `updateServiceInstance`. An illegal step is a 409 from the library's §7.26 rule, and an
  unknown serial is a 404.
- **Stock view:** `GET /api/products/{id}/stock` gains `kind` (`GOODS` | `SERVICE`; `null` while untracked). For a
  service, `available` is the slots on sale now, `reserved` is the booked slots, and the new `heldBack` field is the
  scheduled, unbooked slots not on sale. `onOrder` is 0, `needsRestock` is false and `instances` is empty, since
  slots have their own list.
- **Orders:** `OrderStock` is unchanged in flow. It saves its own request record and a UUID reservation id (both
  done in #73). For a service, `ProductStock` gains `slots`, the booked slots' `{serial, scheduledStart,
  scheduledEnd}`, read through `findServiceInstance`. For goods, `slots` is empty.
- **Who booked a slot:** `OrderStock` can map a reservation id back to its order, because the app's
  `order_stock_request` table gains an `order_id` column (Flyway V11). The slot list uses this for `booking`.
- **The goods endpoints refuse services:** `POST /api/products/{id}/stock` answers 409 "is a service: schedule
  slots instead" for a service product, and `PUT .../inventory` answers 409 when the product has a service entry.

## Back office

- **Product page:** an untracked product offers two buttons, **Track stock** (goods, Phase 16) and **Track as a
  service**. The second opens a small form with the capacity manager select and an optional cancellation rule. A
  service product shows a **Slots** card in place of the Stock card:
  - a summary line, "On sale N · Held back N · Booked N";
  - the line "Released by: <capacity manager description>";
  - an **Add slots** form (first start, minutes, how many, every N minutes);
  - a table of the next 28 days with Time, Status, Booking and Sale, where Booking links to the order and Sale shows
    "On sale" or "Held back". A row menu holds Reschedule, Start, Complete and Cancel, offered only where Figure 7.25
    allows them.
- **Order page:** the stock panel shows a booked service as "Booked: Tue 6 Jan 10:00–12:00, …" instead of serials.
  Waiting, delivered and released states read as they do for goods.
- The footer is unchanged.

## Demo data

A new `ServiceRunner` (`@Order(5)`, gated by `archetypes.widget-sale.enabled` and `@Transactional`):

- Adds the product **INSTALL-1, "Widget installation"**, at 45.00 GBP. Run first if the catalogue lacks it.
- Tracks INSTALL-1 as a service with the capacity manager `twoWeeksAhead` and the cancellation rule `NOT paid`.
- Schedules two 2-hour slots (10:00 and 14:00 UTC) on each weekday for the next 4 weeks, starting tomorrow. That
  gives about 40 slots, roughly half on sale and half held back.
- Bob opens one sales order for 1 × INSTALL-1, which books the first slot on sale (slots are scheduled in time order, so it is also the earliest).

## Testing

- **Spring:** `ServiceStockApiTest` runs in both wirings, abstract like `OrderStockApiTest` with two concrete
  subclasses. It covers tracking, scheduling, listing, on sale against held back, slot events, an order booking the
  earliest slot on sale, the waiting list served by new slots, cancel and close. Also `TwoWeeksAheadTest`, the
  runner test, `SchemaMigrationTest` for V11, and `AboutController` unchanged.
- **Web:** `SlotsCard` and its tests; `TrackServiceForm` and its tests; `OrderStockPanel` with slots; `ProductPage`
  choosing between the cards.
- **Cucumber:** `features/journey/services.feature` with four scenarios: slots beyond 14 days are held back; an order
  books the earliest slot on sale; a full schedule puts the order on the waiting list and a new slot serves it;
  rescheduling a booked slot keeps the booking.
- The JaCoCo floors hold (Spring 0.99 line, 0.98 branch).

## Calls made (hands-off; the user can overrule)

- Booking goes through orders (approach A) rather than a separate booking API.
- The slot booked is the first reservable one in scheduling order (the library's rule). No slot picking.
- The demo's capacity manager uses a 14-day release horizon, and the slot list's default window is 28 days.
- Times are UTC throughout. The UI formats them in the browser's zone.
- Recording `order_id` with each request is a new column, which is fine because the database is in-memory H2.

## Left to the builder

- The exact component layout inside the Slots card, following the clean-and-light style.
- Whether the row menu hides illegal steps or disables them. Hiding them matches the order page.
