Feature: Finding parties
  A party (§4.4) is found by any of its names, whole and ignoring case, or by its identifier. Responses say who a
  party is and its addresses (§4.11–4.15).

  Background:
    Given the widget sale has been recorded

  Scenario: An organization is found by its name, in any case
    When I GET "/api/parties?name=acme LTD"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON has:
      | /0/id           | <acme>        |
      | /0/kind         | ORGANIZATION  |
      | /0/name         | Acme Ltd      |
      | /0/description  | makes widgets |
    And the response JSON at "/0/registeredIdentifiers" has 0 items

  Scenario: A party is found by its identifier, with its addresses
    When I GET "/api/parties/<bob>"
    Then the response status is 200
    And the response JSON has:
      | /id   | <bob>     |
      | /kind | PERSON    |
      | /name | Bob Jones |
      | /addresses/0/kind | GEOGRAPHIC |
    And the response JSON at "" has 6 items

  Scenario: Names match whole
    When I GET "/api/parties?name=Acme"
    Then the response status is 200
    And the response JSON at "" has 0 items

  Scenario: A blank name is refused
    When I GET "/api/parties?name=%20"
    Then the response is a problem with status 400 saying "name"

  Scenario: An unknown identifier is not found
    When I GET "/api/parties/nobody"
    Then the response is a problem with status 404 saying "no party nobody"
