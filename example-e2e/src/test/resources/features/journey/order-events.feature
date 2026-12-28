Feature: The rest of the order events, over the API
  Phase 17 (ch 9): past the basic lifecycle, an order takes discounts (§9.17), invoices, payments and refunds on
  either side (§9.20), and amendments to its lines (§9.14), parties (§9.15) and terms (§9.16). The library also
  records corrections against events already in the trail: items rejected from a despatch, and items returned after
  a cancellation. The order's history tells each in plain English.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"
    And Acme lists the widget at 2.50, or 2.25 for 10 or more
    And Bob has ordered 3 widgets
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    Then the response JSON at "/total/amount" is "8.8125"

  Scenario: A discount lowers the balance and is then withdrawn
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DISCOUNT", "discounts": [{"kind": "PERCENTAGE", "percentage": "10", "reason": "loyal customer"}]}
      """
    Then the response status is 200
    And the response JSON has:
      | /discountedTotal/amount | 7.93125                      |
      | /balance/amount         | 7.93125                      |
      | /discounts/0/reason     | loyal customer               |
      | /history/1/summary      | 10% off (loyal customer)     |
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DISCOUNT", "add": false,
       "discounts": [{"kind": "PERCENTAGE", "percentage": "10", "reason": "loyal customer"}]}
      """
    Then the response JSON has:
      | /discountedTotal/amount | 8.8125              |
      | /history/2/summary      | Discounts withdrawn |
    And the response JSON at "/discounts" has 0 items

  Scenario: A line is amended, and the history shows it
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "AMEND_LINE", "target": "1", "reason": "wants more",
       "newLine": {"productType": "WIDGET-1", "quantity": 4, "taxes": [{"type": "VAT", "rate": "17.5"}]}}
      """
    Then the response status is 200
    And the response JSON has:
      | /lines/0/id            | 1                            |
      | /lines/0/numberOrdered | 4                            |
      | /lines/0/taxes/0/rate  | 17.5                         |
      | /total/amount          | 11.75                        |
      | /history/1/type        | AmendOrderLine               |
      | /history/1/summary     | Line 1 changed to 4 × Widget |
    And the stored orders "<order>" has events containing "AmendOrderLineEvent"

  Scenario: An invoice is raised, then paid
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "INVOICE", "amount": "8.81", "currency": "GBP", "due": "2027-01-31"}
      """
    Then the response JSON has:
      | /amountInvoiced/amount | 8.81                                   |
      | /amountPaid/amount     | 0                                      |
      | /history/1/identifier  | INV-1                                  |
      | /history/1/summary     | Invoice INV-1 for £8.81, due 31 Jan 2027 |
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "8.81", "currency": "GBP", "invoiceIdentifier": "INV-1"}
      """
    Then the response JSON has:
      | /amountPaid/amount | 8.81                      |
      | /history/2/summary | Payment of £8.81 accepted |

  Scenario: A cancelled sales order is refunded
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "8.81", "currency": "GBP"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CANCEL", "reason": "changed my mind"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "MAKE_REFUND", "amount": "8.81", "currency": "GBP"}
      """
    Then the response status is 200
    And the response JSON has:
      | /status            | CANCELLED              |
      | /amountPaid/amount | 0                      |
      | /history/3/summary | Refund of £8.81 made   |

  Scenario: Items on a despatch are rejected, and returns are recorded after a cancellation
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 2}]}
      """
    And I POST to "/api/orders/<order>/rejections" with:
      """
      {"event": "D-1", "line": "1", "count": 1, "reason": "dented"}
      """
    Then the response status is 200
    And the response JSON at "/history/1/summary" is "Despatched 2 items (D-1), 1 rejected"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CANCEL", "reason": "no longer needed"}
      """
    And I POST to "/api/orders/<order>/returns" with:
      """
      {"event": 2, "items": [{"line": "1", "reason": "unopened"}]}
      """
    Then the response status is 200
    And the response JSON at "/history/2/summary" is "Cancelled: no longer needed, 1 item returned"
    When I POST to "/api/orders/<order>/returns" with:
      """
      {"event": 0, "items": [{"line": "1"}]}
      """
    Then the response is a problem with status 400 saying "items are returned after a cancellation or a line amendment, not after Opened"

  Scenario: A purchase order is paid and refunded
    Given the organization "Widget Works" with identifier "supplier"
    When I POST to "/api/orders" with:
      """
      {"kind": "PURCHASE",
       "parties": {"VENDOR": "supplier", "PAYMENT_RECEIVER": "supplier", "ORDER_INITIATOR": "acme",
                   "PURCHASER": "acme"},
       "orderReceiver": "acme",
       "lines": [{"productType": "WIDGET-1", "quantity": 3, "taxes": [{"type": "VAT", "rate": "0"}]}]}
      """
    And I remember the response JSON at "/id" as "purchase"
    And I POST to "/api/orders/<purchase>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<purchase>/events" with:
      """
      {"type": "MAKE_PAYMENT", "amount": "7.50", "currency": "GBP"}
      """
    Then the response JSON at "/amountPaid/amount" is "7.5"
    When I POST to "/api/orders/<purchase>/events" with:
      """
      {"type": "ACCEPT_REFUND", "amount": "2.50", "currency": "GBP"}
      """
    Then the response JSON has:
      | /amountPaid/amount | 5                          |
      | /history/2/summary | Refund of £2.50 accepted   |
