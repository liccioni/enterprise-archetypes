Feature: The widget sale, over the API
  The demo's journey end to end: Acme lists a widget with a volume price (§7.22), Bob orders twelve, Acme despatches
  them, Bob pays and the order closes (§9.10–9.20). The order's status is derived from its events, which are stored
  as its audit trail.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"

  Scenario: Acme lists a widget with a list price and a volume price
    When I POST to "/api/products" with:
      """
      {"id": "WIDGET-1", "name": "Widget", "description": "a standard widget",
       "prices": [
         {"amount": "2.50", "currency": "GBP"},
         {"amount": "2.25", "currency": "GBP", "rule": {"name": "volume discount", "condition": "quantityOrdered >= 10"}}
       ]}
      """
    Then the response status is 201
    And the response header "Location" ends with "/api/products/WIDGET-1"
    And the response JSON has:
      | /name                              | Widget                    |
      | /prices/1/preconditions/name       | volume discount           |
      | /prices/1/preconditions/rules/0/terms/2/operator | GREATER_THAN_OR_EQUAL_TO |
    And the database has 1 row in product_type where id is "WIDGET-1"
    And the database has 2 rows in product_type_price
    When I GET "/api/products/WIDGET-1/prices?quantity=12"
    Then the response JSON at "/0/amount/amount" is "2.25"

  Scenario: Bob orders twelve widgets, Acme despatches them, Bob pays and the order closes
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    When I POST to "/api/orders" with:
      """
      {"kind": "SALES", "salesChannel": "telephone",
       "parties": {"VENDOR": "acme", "PAYMENT_RECEIVER": "acme", "ORDER_INITIATOR": "bob", "PURCHASER": "bob"},
       "orderReceiver": "bob",
       "lines": [{"productType": "WIDGET-1", "quantity": 12, "taxes": [{"type": "VAT", "rate": "17.5"}]}]}
      """
    Then the response status is 201
    And the response JSON has:
      | /status                    | INITIALIZING |
      | /lines/0/id                | 1            |
      | /lines/0/description       | Widget       |
      | /lines/0/unitPrice/amount  | 2.25         |
      | /total/amount              | 31.725       |
      | /parties/PURCHASER/name    | Bob Jones    |
    When I remember the response JSON at "/id" as "order"
    Then the response header "Location" ends with "/api/orders/<order>"
    And the database has 1 row in orders where id is "<order>"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    Then the response JSON at "/status" is "OPEN"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 12}]}
      """
    Then the response JSON at "/lines/0/numberOutstanding" is "0"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "ACCEPT_PAYMENT", "amount": "31.73", "currency": "GBP"}
      """
    Then the response JSON at "/amountPaid/amount" is "31.73"
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CLOSE"}
      """
    Then the response JSON at "/status" is "CLOSED"
    And the stored orders "<order>" has events containing "DespatchEvent"
    When I GET "/api/parties/bob/orders?role=PURCHASER"
    Then the response JSON at "" has 1 item
    And the response JSON at "/0/status" is "CLOSED"

  Scenario: A small order gets the list price
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    When Bob orders 3 widgets
    Then the response JSON at "/lines/0/unitPrice/amount" is "2.5"

  Scenario: An order can be cancelled before it is despatched
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    And Bob has ordered 12 widgets
    When I POST to "/api/orders/<order>/events" with:
      """
      {"type": "OPEN"}
      """
    And I POST to "/api/orders/<order>/events" with:
      """
      {"type": "CANCEL", "reason": "changed his mind"}
      """
    Then the response status is 200
    And the response JSON at "/status" is "CANCELLED"

  Scenario Outline: An event the order can't take is refused, and the stored order stays as it was
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    And Bob has ordered 12 widgets
    When I POST to "/api/orders/<order>/events" with:
      """
      <event>
      """
    Then the response status is <status>
    When I GET "/api/orders/<order>"
    Then the response JSON at "/status" is "INITIALIZING"

    Examples:
      | event                                                                                 | status |
      | {"type": "CLOSE"}                                                                     | 409    |
      | {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 12}]} | 409 |
      | {"type": "REFUND"}                                                                    | 400    |
      | {}                                                                                    | 400    |
      | {"type": "ACCEPT_PAYMENT", "amount": "1"}                                             | 400    |
      | {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": []}                        | 400    |

  Scenario Outline: An order the catalog or the parties can't support is refused, and nothing is stored
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    When I POST to "/api/orders" with:
      """
      <order>
      """
    Then the response is a problem with status 400 saying "<detail>"
    And the database has 0 rows in orders

    Examples:
      | order                                                                                       | detail                     |
      | {"kind": "SALES", "lines": [{"productType": "GADGET-9", "quantity": 1}]}                    | no product type GADGET-9   |
      | {"kind": "SALES", "parties": {"VENDOR": "nobody"}, "lines": []}                             | no party nobody            |
      | {"kind": "SALES", "orderReceiver": "nobody", "lines": []}                                   | no party nobody            |
      | {"kind": "BARTER", "lines": []}                                                             | kind must be SALES or PURCHASE |
      | {"kind": "SALES", "lines": [{"productType": "WIDGET-1", "quantity": 0}]}                    | quantity must be at least 1 |

  Scenario: Events for an unknown order are not found
    When I POST to "/api/orders/no-such-order/events" with:
      """
      {"type": "OPEN"}
      """
    Then the response is a problem with status 404 saying "no order no-such-order"

  Scenario: A product type is listed only once
    Given Acme lists the widget at 2.50, or 2.25 for 10 or more
    When I POST to "/api/products" with:
      """
      {"id": "WIDGET-1", "name": "Widget again", "prices": [{"amount": "1", "currency": "GBP"}]}
      """
    Then the response is a problem with status 409 saying "WIDGET-1 is already listed"

  Scenario Outline: A product type the archetype refuses is a bad request
    When I POST to "/api/products" with:
      """
      <product>
      """
    Then the response status is 400
    And the database has 0 rows in product_type

    Examples:
      | product                                                                                                  |
      | {"id": "W", "name": "W", "prices": [{"amount": "1", "currency": "XXX"}]}                                 |
      | {"id": "W", "name": "W", "prices": [{"amount": "1", "currency": "GBP", "rule": {"name": "r", "condition": "quantityOrdered >="}}]} |
      | {"id": "W", "name": " ", "prices": []}                                                                   |
      | {"name": "W"}                                                                                            |
