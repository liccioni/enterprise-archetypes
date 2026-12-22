Feature: Adding parties
  The API's one write so far: a person or an organization, with the identifier chosen by the server and stored in
  the party tables.

  Scenario: A person is added, stored and then found by name
    When I POST to "/api/parties" with:
      """
      {"kind": "PERSON", "givenName": "Carol", "familyName": "Smith", "description": "a new customer"}
      """
    Then the response status is 201
    And the response JSON has:
      | /kind        | PERSON         |
      | /name        | Carol Smith    |
      | /description | a new customer |
    When I remember the response JSON at "/id" as "carol"
    Then the response header "Location" ends with "/api/parties/<carol>"
    And the database has 1 row in party
    And the stored party "<carol>" has kind "PERSON"
    And the database has 1 row in party_person_name where family_name is "Smith"
    When I GET "/api/parties?name=carol smith"
    Then the response JSON at "/0/id" is "<carol>"

  Scenario: An organization is added
    When I POST to "/api/parties" with:
      """
      {"kind": "ORGANIZATION", "name": "Widget World"}
      """
    Then the response status is 201
    And the response JSON at "/description" is "null"
    And the database has 1 row in party_organization_name where name is "Widget World"

  Scenario Outline: A party the library won't accept is refused, and nothing is stored
    When I POST to "/api/parties" with:
      """
      <request>
      """
    Then the response is a problem with status 400 saying "<detail>"
    And the database has 0 rows in party

    Examples:
      | request                                           | detail                               |
      | {"kind": "ROBOT", "name": "R2"}                   | kind must be PERSON or ORGANIZATION  |
      | {"name": "No kind"}                               | kind must be PERSON or ORGANIZATION  |
      | {"kind": "PERSON", "givenName": "Cher"}           | familyName is required               |
      | {"kind": "ORGANIZATION"}                          | name is required                     |
      | {"kind": "ORGANIZATION", "name": " "}             | name                                 |
