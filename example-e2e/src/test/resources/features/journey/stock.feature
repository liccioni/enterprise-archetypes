Feature: Stock tied to orders, over the API
  Phase 16 (§8.2–8.9): a stock-tracked product is reserved when a sales order opens, delivered when it is despatched
  and released when it is cancelled before payment. An order that wants more than is in stock waits, and receiving a
  purchase order serves it. The restock rule weighs what is available plus what is on order against a reorder level.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"
    And the organization "Northern Widget Works" with identifier "northern"
    And Acme lists the widget at 2.50, or 2.25 for 10 or more
    When I PUT to "/api/products/WIDGET-1/inventory" with:
      """
      {"cancellation": {"name": "unpaid", "condition": "NOT paid"},
       "restock": {"name": "low", "condition": "cover < reorderLevel"},
       "restockContext": {"reorderLevel": 25}}
      """
    Then the response status is 201
    When I POST to "/api/products/WIDGET-1/stock" with:
      """
      {"count": 20}
      """
    Then the response JSON has:
      | /available            | 20            |
      | /instances/0/serial   | WIDGET-1-0001 |
      | /instances/19/serial  | WIDGET-1-0020 |
      | /needsRestock         | true          |

  Scenario: Opening an order reserves its widgets
    When Bob orders 6 widgets
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    Then the response JSON has:
      | /stock/0/product | WIDGET-1 |
      | /stock/0/state   | RESERVED |
    And the response JSON at "/stock/0/serials" has 6 items
    When I GET "/api/products/WIDGET-1/stock"
    Then the response JSON has:
      | /available    | 14   |
      | /reserved     | 6    |
      | /needsRestock | true |

  Scenario: A big order waits for stock until a purchase order is received, then is delivered
    When Bob orders 25 widgets
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    Then the response JSON has:
      | /stock/0/state           | WAITING |
      | /stock/0/waitingPosition | 1       |
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 25}]}
      """
    Then the response is a problem with status 409 saying "waiting for stock"
    When I POST to "/api/orders" with:
      """
      {"kind": "PURCHASE", "salesChannel": "email",
       "parties": {"VENDOR": "northern", "PAYMENT_RECEIVER": "northern", "ORDER_INITIATOR": "acme", "PURCHASER": "acme"},
       "orderReceiver": "acme",
       "lines": [{"productType": "WIDGET-1", "quantity": 10, "unitPrice": "1.20", "currency": "GBP",
                  "taxes": [{"type": "VAT", "rate": "0"}]}]}
      """
    Then the response status is 201
    When I remember the response JSON at "/id" as "purchase"
    And I POST to "/api/orders/<purchase>/events" with:
      """
      {"type": "OPEN"}
      """
    And I GET "/api/products/WIDGET-1/stock"
    Then the response JSON at "/onOrder" is "10"
    When I POST to "/api/orders/<purchase>/events" with:
      """
      {"type": "RECEIPT"}
      """
    Then the response status is 200
    When I GET "/api/orders/<order>"
    Then the response JSON at "/stock/0/state" is "RESERVED"
    And the response JSON at "/stock/0/serials" has 25 items
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DESPATCH", "despatchIdentifier": "D-2", "lines": [{"line": "1", "quantity": 25}]}
      """
    Then the response JSON at "/stock/0/state" is "FULFILLED"
    When I GET "/api/products/WIDGET-1/stock"
    Then the response JSON has:
      | /available | 5 |
      | /onOrder   | 0 |
    And the response JSON at "/instances/4/serial" is "WIDGET-1-0030"

  Scenario: Cancelling before payment releases the widgets; after payment it is refused
    When Bob orders 6 widgets
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CANCEL", "reason": "changed my mind"}
      """
    Then the response JSON at "/stock/0/state" is "CANCELLED"
    When I GET "/api/products/WIDGET-1/stock"
    Then the response JSON at "/available" is "20"
    When Bob orders 6 widgets
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "17.63", "currency": "GBP"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CANCEL", "reason": "too late"}
      """
    Then the response is a problem with status 409 saying "doesn't allow cancelling"
    When I GET "/api/orders/<order>"
    Then the response JSON at "/status" is "OPEN"

  Scenario: An order that still holds stock can't be closed
    When Bob orders 6 widgets
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CLOSE"}
      """
    Then the response is a problem with status 409 saying "despatch or cancel it first"
