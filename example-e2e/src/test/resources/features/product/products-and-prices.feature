Feature: Product types and their prices
  Product types (§7.6) are found by name, category or catalog entry, and quoted by evaluating each price's rules
  against the quantity ordered (§7.22).

  Background:
    Given the widget sale has been recorded

  Scenario Outline: The widget is found by name or catalog entry
    When I GET "/api/products?<filter>"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON at "/0/id" is "WIDGET-1"
    And the response JSON at "/0/prices" has 2 items

    Examples:
      | filter                      |
      | name=widget                 |
      | catalogIdentifier=WIDGET-1  |

  Scenario: A category with nothing in it finds nothing
    When I GET "/api/products?category=gadgets"
    Then the response status is 200
    And the response JSON at "" has 0 items

  Scenario Outline: A search needs exactly one filter
    When I GET "/api/products<query>"
    Then the response is a problem with status 400 saying "give exactly one of name, category or catalogIdentifier"

    Examples:
      | query                       |
      |                             |
      | ?name=Widget&category=parts |

  Scenario: A product type is read with every price and the rule that limits it
    When I GET "/api/products/WIDGET-1"
    Then the response status is 200
    And the response JSON has:
      | /name                        | Widget          |
      | /prices/0/amount/amount      | 2.5             |
      | /prices/0/preconditions      | null            |
      | /prices/1/amount/amount      | 2.25            |
      | /prices/1/preconditions/name | volume discount |

  Scenario Outline: A quote lists the prices the quantity earns, cheapest first
    When I GET "/api/products/WIDGET-1/prices?quantity=<quantity>"
    Then the response status is 200
    And the response JSON at "" has <count> items
    And the response JSON at "/0/amount/amount" is "<cheapest>"

    Examples:
      | quantity | count | cheapest |
      | 1        | 1     | 2.5      |
      | 9        | 1     | 2.5      |
      | 10       | 2     | 2.25     |
      | 12       | 2     | 2.25     |

  Scenario: A quote can be asked for a given time
    When I GET "/api/products/WIDGET-1/prices?quantity=12&at=2026-12-04T11:00:00Z"
    Then the response JSON at "" has 2 items

  Scenario Outline: A quote the API can't give is refused
    When I GET "/api/products/WIDGET-1/prices?<query>"
    Then the response is a problem with status 400 saying "<detail>"

    Examples:
      | query                       | detail                           |
      | quantity=0                  | quantity must be at least 1      |
      | quantity=1&at=tomorrow      | at must be an ISO-8601 instant   |

  Scenario: An unknown product type is not found
    When I GET "/api/products/GADGET-9"
    Then the response is a problem with status 404 saying "no product type GADGET-9"
