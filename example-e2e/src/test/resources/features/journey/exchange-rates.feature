Feature: Money tools, over the API
  Phase 18a (ch 11): exchange rates between the app's currencies, each valid for a period and optionally of a type
  (§11.8), a converter that uses the rate valid at an instant, an order's totals in another currency at the rate valid
  when it was created, and how each payment was made (§11.10). A card is only ever taken by its last four digits.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"
    And Acme lists the widget at 2.50, or 2.25 for 10 or more

  Scenario: A rate is recorded and an amount converted at it
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "USD", "rate": "1.27", "validFrom": "2026-01-01T00:00:00Z",
       "validTo": "2026-07-01T00:00:00Z"}
      """
    Then the response status is 201
    And the database has 1 row in exchange_rate
    When I GET "/api/conversions?amount=100&from=GBP&to=USD&at=2026-03-01T00:00:00Z"
    Then the response status is 200
    And the response JSON has:
      | /converted/amount   | 127  |
      | /converted/currency | USD  |
      | /rate/rate          | 1.27 |
    When I GET "/api/conversions?amount=100&from=GBP&to=USD&at=2026-08-01T00:00:00Z"
    Then the response status is 404

  Scenario: A rate that overlaps another of the same pair and type is refused
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "EUR", "rate": "1.17", "validFrom": "2026-01-01T00:00:00Z"}
      """
    Then the response status is 201
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "EUR", "rate": "1.18", "validFrom": "2026-06-01T00:00:00Z"}
      """
    Then the response status is 409
    And the database has 1 row in exchange_rate
    When I POST to "/api/exchange-rate-types" with:
      """
      {"identifier": "card", "description": "Rates a card network applies"}
      """
    And I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "EUR", "rate": "1.15", "validFrom": "2026-06-01T00:00:00Z", "type": "card"}
      """
    Then the response status is 201
    And the database has 2 rows in exchange_rate

  Scenario: A rate with no end is ended, so a later rate for the pair fits
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "EUR", "rate": "1.17", "validFrom": "2026-01-01T00:00:00Z"}
      """
    Then the response status is 201
    And I remember the response JSON at "/id" as "rate"
    When I POST to "/api/exchange-rates/<rate>/end" with:
      """
      {"validTo": "2025-12-01T00:00:00Z"}
      """
    Then the response is a problem with status 400 saying "can't end before it starts"
    When I POST to "/api/exchange-rates/<rate>/end" with:
      """
      {"validTo": "2026-06-01T00:00:00Z"}
      """
    Then the response status is 200
    And the response JSON at "/validTo" is "2026-06-01T00:00:00Z"
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "EUR", "rate": "1.18", "validFrom": "2026-06-01T00:00:00Z"}
      """
    Then the response status is 201
    And the database has 2 rows in exchange_rate

  Scenario: An amount converted to its own currency is unchanged
    When I GET "/api/conversions?amount=100&from=GBP&to=GBP"
    Then the response status is 200
    And the response JSON has:
      | /converted/amount | 100 |
      | /rate/rate        | 1   |

  Scenario: An order is shown in another currency at the rate valid when it was created
    Given Bob has ordered 3 widgets
    When I POST to "/api/exchange-rates" with:
      """
      {"from": "GBP", "to": "USD", "rate": "1.25", "validFrom": "2026-01-01T00:00:00Z"}
      """
    And I GET "/api/orders/<order>?currency=USD"
    Then the response status is 200
    And the response JSON has:
      | /converted/currency      | USD       |
      | /converted/rate          | 1.25      |
      | /converted/total/amount  | 11.015625 |
      | /converted/total/currency | USD      |
    When I GET "/api/orders/<order>?currency=EUR"
    Then the response JSON at "/converted/rate" is "null"

  Scenario: A payment taken by card shows only the card's last four digits
    Given Bob has ordered 3 widgets
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "8.81", "currency": "GBP",
       "method": {"type": "CARD", "association": "Visa", "last4": "4242", "nameOnCard": "B JONES",
                  "expiry": "2029-08", "billingAddress": "2 Mill Road, Manchester"}}
      """
    Then the response status is 200
    And the response JSON at "/history/1/summary" is "Payment of £8.81 accepted by card (Visa •••• 4242)"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "1", "currency": "GBP",
       "method": {"type": "CARD", "association": "Visa", "last4": "4111111111111111", "nameOnCard": "B JONES",
                  "expiry": "2029-08", "billingAddress": "2 Mill Road, Manchester"}}
      """
    Then the response status is 400

  Scenario: A refund made by cheque
    Given Bob has ordered 3 widgets
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "10", "currency": "GBP", "method": {"type": "CASH"}}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "MAKE_REFUND", "amount": "1.19", "currency": "GBP",
       "method": {"type": "CHEQUE", "chequeNumber": "000123", "accountName": "Acme Ltd", "accountNumber": "12345678",
                  "bankName": "Northern Bank", "bankAddress": "1 High Street, Leeds",
                  "bankIdentificationNumber": "40-12-34", "payee": "Bob Jones"}}
      """
    Then the response status is 200
    And the response JSON has:
      | /history/1/summary | Payment of £10.00 accepted by cash      |
      | /history/2/summary | Refund of £1.19 made by cheque 000123   |
