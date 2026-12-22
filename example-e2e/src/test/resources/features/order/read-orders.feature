Feature: Reading orders
  An order (§9.3) is read whole by its identifier, or listed through a party and the role it plays (§9.4). Payments
  never appear, only the amount paid.

  Background:
    Given the widget sale has been recorded

  Scenario: The widget sale reads back closed, delivered and paid
    When I GET "/api/orders/<order>"
    Then the response status is 200
    And the response JSON has:
      | /kind                       | SALES     |
      | /status                     | CLOSED    |
      | /salesChannel               | telephone |
      | /parties/VENDOR/id          | <acme>    |
      | /parties/PURCHASER/name     | Bob Jones |
      | /lines/0/productType        | WIDGET-1  |
      | /lines/0/numberOrdered      | 12        |
      | /lines/0/numberOutstanding  | 0         |
      | /lines/0/unitPrice/amount   | 2.25      |
      | /total/amount               | 31.725    |
      | /total/currency             | GBP       |
      | /amountPaid/amount          | 31.73     |
      | /balance/amount             | -0.005    |

  Scenario Outline: A party's orders are listed by the role it plays
    When I GET "/api/parties/<<party>>/orders?role=<role>"
    Then the response status is 200
    And the response JSON at "" has <count> items

    Examples:
      | party | role             | count |
      | bob   | PURCHASER        | 1     |
      | bob   | ORDER_RECEIVER   | 1     |
      | bob   | VENDOR           | 0     |
      | acme  | VENDOR           | 1     |
      | acme  | PAYMENT_RECEIVER | 1     |

  Scenario: An unknown role is refused
    When I GET "/api/parties/<bob>/orders?role=CUSTOMER"
    Then the response status is 400

  Scenario: An unknown order is not found
    When I GET "/api/orders/no-such-order"
    Then the response is a problem with status 404 saying "no order no-such-order"
