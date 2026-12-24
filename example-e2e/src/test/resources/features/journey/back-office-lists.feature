Feature: The lists behind the back office's tables
  Parties, products and orders are listed whole, so the back office can show them in tables: parties with their
  addresses and the roles they play, products as they are catalogued, orders newest first with their purchaser and
  total.

  Background:
    Given the widget sale has been recorded

  Scenario: All parties are listed sorted by name, with their roles
    When I GET "/api/parties"
    Then the response status is 200
    And the response JSON at "" has 2 items
    And the response JSON has:
      | /0/id             | <acme>       |
      | /0/kind           | ORGANIZATION |
      | /0/name           | Acme Ltd     |
      | /0/addresses/0/kind | GEOGRAPHIC |
      | /1/id             | <bob>        |
      | /1/name           | Bob Jones    |
    And the response JSON at "/0/roles" has 0 items

  Scenario: A party's row names the roles it plays
    When I POST to "/api/role-types" with:
      """
      {"name": "Customer", "description": "buys from us", "playedBy": ["PERSON"]}
      """
    Then the response status is 201
    When I POST to "/api/parties/bob/roles" with:
      """
      {"type": "Customer"}
      """
    Then the response status is 201
    When I GET "/api/parties"
    Then the response JSON at "/1/roles/0" is "Customer"
    And the response JSON at "/1/roles" has 1 item

  Scenario: Parties are searched by part of their name, in any case
    When I GET "/api/parties?q=JONES"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON at "/0/id" is "<bob>"

  Scenario: Text can't be combined with a name
    When I GET "/api/parties?q=a&name=Acme Ltd"
    Then the response status is 400

  Scenario: All products are listed
    When I GET "/api/products"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON at "/0/id" is "WIDGET-1"

  Scenario: Orders are listed with their purchaser and total
    When I GET "/api/orders"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON has:
      | /0/id             | <order>   |
      | /0/status         | CLOSED    |
      | /0/purchaser/id   | <bob>     |
      | /0/purchaser/name | Bob Jones |
      | /0/total/currency | GBP       |

  Scenario Outline: Orders are listed by a party that plays a role in them
    When I GET "/api/orders?partyId=<<party>>"
    Then the response status is 200
    And the response JSON at "" has 1 item

    Examples:
      | party |
      | bob   |
      | acme  |

  Scenario: A party that plays no role in any order has none listed
    When I GET "/api/orders?partyId=nobody"
    Then the response status is 200
    And the response JSON at "" has 0 items
