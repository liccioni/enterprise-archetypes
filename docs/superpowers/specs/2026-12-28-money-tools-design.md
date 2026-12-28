# Phase 18a: Money tools: design

Date: 2026-12-28. Issue #26 (Phase 18: quantity and money tools), split into 18a (money, this doc) and 18b
(quantity, units and rounding, a later doc).

## Intent

The library's money chapter (ch 11) is barely visible in the app. Orders use `Money` and the three registered
currencies, and the demo records one hard-coded card payment. Nothing shows exchange rates, the currency converter, or
how a payment was made. Per the project rule, every library feature is shown through the Spring app (JPA, API, back
office, Cucumber), tied into the back office's work rather than a standalone calculator.

## Goals

- **Exchange rates:** a back-office Exchange rates page. It lists the registered currencies and the exchange rate types
  (§11.8.1), records rates with a validity period and an optional type (§11.8.2), and converts an amount at a chosen
  time. Rates and types are stored with JPA and survive restarts of the app, though not of Render's in-memory database.
- **An order in another currency:** the order page can show its totals (total, discounted, invoiced, paid, balance) in
  another registered currency, at the untyped rate valid at the order's creation date, with the rate shown.
- **Payment methods:** taking or making a payment, or a refund, records how it was paid (§11.10): cash, cheque, or
  card. The history says so, e.g. "Payment of £10.00 accepted by card (Visa •••• 4242)".

## Non-goals

- Units, quantities, rounding strategies and cost per unit: Phase 18b.
- Rate applicability rules on types (`ExchangeRateType.applicabilityRules`, `applicableExchangeRates`). Types are
  stored with identifier, description and validity only. Rules on types can come later; the rule playground already
  shows rules.
- Fetching live rates from an outside service. Rates are entered by hand or seeded.
- Card accounts (`CreditAccount`, `DebitAccount`) on a card payment.
- Pricing products or taking orders in a currency other than the price's own.

## Anti-goals

- Never accept or store a full card number. The API takes the card association and the last four digits only, and
  stores the card number as `•••• 1234`. The demo's existing hard-coded test number is masked the same way.
- No silent conversion: when no rate is valid at the order's date, the page says so instead of guessing with the
  nearest one.
- No floating point: amounts and rates stay `BigDecimal` strings end to end, as now.

## Approaches

1. **Tie into the back office (chosen):** a rates page for managing rates, plus their use where the work happens: the
   order's totals and the payment form. This shows why the archetype exists.
2. **A "Money tools" calculator page only:** cheaper, but it shows the API without a reason to use it, and rates
   entered there would do nothing elsewhere.
3. **Multi-currency orders (price lists per currency):** the most realistic, but it changes pricing and ordering and is
   far bigger than the converter needs.

The user picked approach 1, as part of splitting Phase 18 into 18a and 18b.

## API

Currencies and rates:

- `GET /api/currencies`: the registered currencies, each with code, name, symbol, minor unit symbol and ratio.
- `GET /api/exchange-rate-types`, `POST /api/exchange-rate-types` `{identifier, description?, validFrom?, validTo?}`.
  A duplicate identifier is a 409.
- `GET /api/exchange-rates?from&to&type` (all filters optional), newest validity first.
- `POST /api/exchange-rates` `{from, to, rate, validFrom?, validTo?, type?}`. The library refuses an overlap with a
  rate of the same pair and type (409), an unknown type (400), a non-positive rate or the same currency on both sides
  (400). The response is the stored rate.
- `GET /api/conversions?amount&from&to&at&type`: the money converted at the rate valid at `at` (default now), with the
  rate used: `{amount: Money, converted: Money, rate: RateView}`. No valid rate is a 404 saying which pair and time.
  The amount is unrounded, as `MoneyView` already is.

Orders:

- `GET /api/orders/{id}?currency=USD` adds `converted: {currency, rate, rateValidFrom, total, discountedTotal,
  amountInvoiced, amountPaid, balance}` to the order view, using the untyped rate valid at `dateCreated`. With no such
  rate, `converted` is `{currency, rate: null, ...amounts null}` and the page says "No GBP→USD rate on 4 Dec 2026". The
  same currency as the order's is a 400; an unknown currency is a 400. Without the parameter, `converted` is null.
- Payment events (`ACCEPT_PAYMENT`, `MAKE_PAYMENT`, `MAKE_REFUND`, `ACCEPT_REFUND`) take an optional `method`:
  - `{"type": "CASH"}`;
  - `{"type": "CHEQUE", "chequeNumber", "accountName", "accountNumber", "bankName", "bankAddress",
    "bankIdentificationNumber", "payee", "dateWritten"?}` (date defaults to now);
  - `{"type": "CARD", "association", "last4", "nameOnCard", "expiry" (YYYY-MM), "billingAddress"}`. `last4` must be
    four digits, otherwise a 400. The stored card number is `•••• <last4>`.
  - None means the method isn't recorded, as now.
- The history summary appends the method: "by cash", "by cheque 000123", "by card (Visa •••• 4242)".

## Storage

- New tables `exchange_rate_type` (identifier PK, description, valid_from, valid_to) and `exchange_rate` (id, from,
  to, rate, valid_from, valid_to, type nullable), Flyway V12. A `JpaCurrencyConverter` implements the library's
  `CurrencyConverter` over them, and the library's overlap check stays the authority. The JPA converter checks against
  the stored rates the same way `InMemoryCurrencyConverter` does.
- Payment methods are already stored inside the order's event JSON (`OrderEventsJson` handles `Cash`, `Check` and
  `PaymentCard`); no migration is needed for them.

## Back office

- **Exchange rates page** (`/exchange-rates`, a nav entry after Rules):
  - Currencies: a small table of code, name and symbol.
  - Rate types: a table and an Add form.
  - Rates: a table (pair, rate, valid from–to, type) with filters, and an Add rate form.
  - Convert: amount, from, to, time and type, showing the result and the rate used.
- **Order page:** a "Show in" select beside the totals (registered currencies other than the order's). When chosen, a
  second totals line in that currency, with "at 1.2700 from 1 Dec 2026", or the no-rate message.
- **Payment forms** (Take payment on Next steps, and Pay / Refund / Accept refund on the Money card): a "Paid by"
  segmented control (Not recorded, Cash, Cheque, Card) that reveals the fields for the method. Take payment, a
  one-click action today, opens a small form when a method is chosen.

## Demo data

`ExchangeRatesRunner` (`@Order(7)`, same gating, `@Transactional`):

- Type `card`, described as "Rates a card network applies".
- Untyped GBP→EUR and GBP→USD rates valid over the last 30 days and the next 30, plus older rates for the previous
  month, so the order page can convert both new and older demo orders. Also card-typed GBP→USD rates.
- The widget sale's payment is masked to `•••• 1111`.
- The Phase 17 showcase invoice is unchanged.

## Testing

- **Spring:**
  - `ExchangeRateApiTest`: types, rates, filters, overlap (409), unknown type, bad rate, conversion with and without a
    rate, typed conversion.
  - `OrderConversionApiTest`: an order shown in USD at the order date's rate, no rate, same currency, unknown currency.
  - `PaymentMethodApiTest`: each method recorded and summarised, a bad last4, a missing cheque field.
  - `JpaCurrencyConverterTest`: overlap and queries match the in-memory converter's.
  - A runner test and `SchemaMigrationTest` (V12).
- **Web:** the Exchange rates page, the order's Show in totals, and the Paid by forms (exact request bodies).
- **Cucumber:** `journey/exchange-rates.feature`:
  - a rate is recorded and an amount converted;
  - an overlapping rate is refused;
  - an order is shown in another currency;
  - a payment is taken by card, and the history shows the masked card;
  - a refund is made by cheque.
- The JaCoCo floors hold (0.99 line, 0.98 branch).

## Calls made (hands-off; the user can overrule)

- Card payments take the last four digits only; the full number is never accepted or stored.
- Conversion of an order uses the untyped rate at the order's creation date, not now, so the figures don't drift.
- Types are stored without applicability rules (non-goal above).
- The rates page is its own nav entry after Rules (the nav is flat; there is no Settings group).

## Left to the builder

- Exact component split of the rates page and the payment forms.
- Column widths, formatting of rates (show as given, up to 6 decimal places).
