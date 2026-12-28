# Phase 18b: Quantity tools: design

Date: 2026-12-28. Issue #26 (Phase 18: quantity and money tools), second half; 18a (money) shipped as v0.11.0.

## Intent

The library's quantity chapter (ch 10) and the money-by-quantity parts of ch 11 barely show in the app. Units only
appear inside a party preference's weight, and nothing shows unit conversion, derived units, the seven rounding
strategies, or money divided by a quantity. The library also has products sold by measure (`MeasuredProductType`,
`MeasuredProductInstance`, §7.24) that the app never uses. Per the project rule, every library feature is shown through
the Spring app (JPA, API, back office, Cucumber), tied into the back office's work where it can be.

## Goals

- **Products sold by measure:** a product type can be measured: a preferred unit and the other units it may be sold in
  (§7.24). Its page shows each price as a cost per preferred unit ("£3.00 per metre"), and quotes a measured quantity
  in any of its units: 250 cm of cable at £3.00 per metre is £7.50. This uses the unit converter, `CostPerUnit` and
  `MeasuredProductInstance.cost`.
- **Units and conversions:** a back-office Units page. It lists the units the app knows: the SI base units, man-hour
  and "one" from the library, plus units added in the app (e.g. centimetre, foot). It shows derived units (m², m/s)
  with the name and symbol the library spells. It records standard conversions (§10.6) and converts a quantity.
  Added units and conversions are stored with JPA.
- **Rounding:** the same page rounds an amount with any of the seven strategies (§11.7.3), each explained in a line,
  so the difference between ROUND_UP, ROUND, ROUND_UP_BY_STEP and the rest is visible on the same number.
- **Money ÷ quantity:** the page divides money by a quantity to give a cost per unit ("£18.37 per man-hour"), and the
  measured product quote shows the cost per unit it used.

## Non-goals

- Ordering by measure. Order lines still count whole items; a measured product is quoted, not ordered. Ordering
  measured quantities would change order lines, stock and the order events, and is its own phase if wanted (#122).
- Chained or inverse conversions. The library converts only along a conversion it was given; the page says when there
  is none instead of combining or inverting conversions (#123).
- Editing party preference weights or customer value (ch 10 quantities used elsewhere); they stay as they are (#124).
- A rounding policy stored per currency or applied to the order totals; display rounding stays as it is (#125).

## Anti-goals

- No floating point: amounts, factors and results stay `BigDecimal` strings end to end.
- No silent conversion: a quote in a unit the product isn't sold in, or with no conversion to its preferred unit, is
  refused with the reason, never priced at a guess.
- Built-in units can't be changed or shadowed: an added unit with a built-in's name or symbol is refused.

## Approaches

1. **Tie into products, plus a Units page (chosen):** measured products show why units, conversion and cost per unit
   exist; the Units page manages units and conversions and holds the rounding and division tools the products don't
   need.
2. **A Units page only:** cheaper, but it shows the API without a reason to use it, as with a money calculator page.
3. **Measured order lines:** the most realistic for selling cable or fabric, but it changes order lines, stock
   reservations and nine order events. Far bigger than the chapter needs; left as a possible later phase.

My pick is 1, the same shape the user chose for 18a.

## Unit references

A unit is written by symbol: a built-in (`m`, `kg`, `s`, `A`, `K`, `mol`, `cd`) or an added one (`cm`, `ft`). The
library's man-hour has no symbol and is written `man-hour`; "one" is written `1`. A derived unit is written as its
terms: symbols separated by spaces or `*`, each with an optional integer power (`m^2`), and everything after a `/`
divided (`m/s`, `kg*m/s^2`). Only base units can be terms, as in the library. The API answers each unit with
`{symbol, name, definition, system}`, where a derived unit's name and symbol are the library's
spelling ("meter^2", "m^2"; "meter·second^-1", "m·s^-1").

## API

Units and conversions:

- `GET /api/units`: built-in and added base units, built-ins first.
- `POST /api/units` `{name, symbol, definition?}`: an added base unit, in no system of units. A name or symbol already
  used is a 409.
- `GET /api/units/describe?unit=kg*m/s^2`: a unit reference as the library sees it, for derived units. A malformed
  reference or unknown symbol is a 400.
- `GET /api/unit-conversions`, `POST /api/unit-conversions` `{source, target, factor}`. A second conversion for the
  same pair is a 409 (the library refuses it); a factor that isn't positive, or the same unit both sides, is a 400.
- `GET /api/quantities/convert?amount&from&to`: `{quantity, converted, factor}`. No conversion is a 404.

Rounding and division:

- `GET /api/rounding?amount&strategy&digits&roundingDigit&step`: `{amount, strategy, rounded}`. A strategy that needs
  a step without one, or digits without them, is a 400 (the library's own checks).
- `GET /api/cost-per-unit?amount&currency&quantity&unit`: money divided by a quantity, `{cost, unit, text}` with text
  like "£18.37 per man-hour". A zero quantity is a 400 (the library throws `ArithmeticException`, which the app maps).

Measured products:

- `NewProduct` gains `measure: {preferred, possible[]}`, optional. A product without it is counted in items, as now.
- `ProductView` gains `measure` (null for a counted product) and, on each price of a measured product, `perUnit`
  (the cost per preferred unit).
- `GET /api/products/{id}/measured-quote?amount&unit&at`: `{quantity, inPreferred, price, cost, costPerUnit}`, using
  the price valid at `at` (default now), with the quantity first converted to the preferred unit. A counted product,
  a unit the product isn't sold in, or no conversion is a 400 with the library's reason.

## Storage

Flyway `V13__units.sql`:

- `unit` (symbol, name, definition): added base units only; built-ins come from the library's `Units`.
- `unit_conversion` (id, source, target, factor `decimal(19, 9)`): standard conversions, sources and targets by unit
  reference.
- `product_type_measure` (product_type_id, preferred_unit) and `product_type_measure_unit` (product_type_id, unit):
  a measured product's units, read into a `MeasuredProductType` alongside the product type.

A `UnitRegistry` component resolves references against the built-ins and the `unit` table; a `JpaUnitConverter`
builds the library's `UnitConverter` from the stored conversions when asked.

## Back office

- **Units** in the left menu, after Exchange rates. Cards: Units (built-in and added, with Add unit), Derived units
  (type a reference, see the library's name and symbol), Conversions (list and Add conversion), Convert, Rounding
  (amount, strategy, digits or step, with the seven strategies explained and every strategy's result for the amount
  shown side by side), and Cost per unit.
- **Products:** the back office has no new-product form (products come from the API and the demo), so a measure is
  set through `POST /api/products`; the Products list marks a measured product "by the metre".
- **Product page:** a measured product shows "Sold by the metre, also in cm and ft", each price as per-unit, and a
  Quote by measure card (amount and unit → "250 cm = 2.5 m, £7.50 at £3.00 per metre").

## Demo data

`UnitsRunner` (`@Order(8)`, under the widget-sale property): added units centimetre (`cm`) and foot (`ft`);
conversions cm→m 0.01, m→cm 100, ft→m 0.3048; and a measured product `CABLE-1` "Speaker cable" sold by the metre,
also in cm and ft, at £3.00 per metre.

## Testing

- Spring: `UnitApiTest` (units, describe, conversions, convert), `RoundingApiTest` (the seven strategies on 31.725
  and -31.725, plus the 400s), `CostPerUnitApiTest`, `MeasuredProductApiTest` (create, view, quote in cm and ft, the
  400s), `UnitRegistryTest`, `JpaUnitConverterTest`, `UnitsRunnerTest`, `SchemaMigrationTest` V13, and `DemoPageTest`
  paths.
- Web: Units page cards, the measured product's page and quote card.
- Cucumber: `journey/units.feature`: a unit and conversion are added and a quantity converted; the seven rounding
  strategies (an outline); money divided by a quantity; a measured product quoted in another unit; a quote in a unit
  the product isn't sold in is refused.
- The JaCoCo floors hold (0.99 line, 0.98 branch).

## Calls made (hands-off; the user can overrule)

- Measured products are quoted, not ordered (see non-goals).
- Units are referenced by symbol, and derived units are written as terms; nothing is stored for derived units.
- Rounding and division are calculations with no storage; the stored parts are units, conversions and product
  measures.
- Added units belong to no system of units; the SI ones stay the library's.
- The demo conversions are one-way except cm↔m, to show that the library doesn't invert a conversion by itself.

## Left to the builder

- The exact wording of each strategy's one-line explanation, taken from `RoundingStrategy`'s javadoc.
- How the derived-unit parser reports a malformed reference, as long as it is a 400 naming the bad part.
- Layout of the Units page cards.
