Feature: Define a relationship, over the API
  The Roles page defines the role types and relationship types the seeded ones (Employer, Employee, Employment) sit
  beside. Acme engages Bob as a contractor: a Contractor role type that requires a qualification (§5.7), and an
  Engagement between an Employer and a Contractor. Once both parties play their roles the relationship is formed and
  listed with each of them; a pair the type doesn't allow is refused.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"
    When I POST to "/api/role-types" with:
      """
      {"name": "Contractor", "description": "works for us on contract", "playedBy": ["PERSON"],
       "requirements": {"name": "qualified", "condition": "yearsQualified >= 2"}}
      """
    Then the response status is 201
    And the response JSON at "/requirements/rules/0/name" is "qualified"
    When I POST to "/api/relationship-types" with:
      """
      {"name": "Engagement", "description": "a contract for services",
       "allowed": [{"client": "Employer", "supplier": "Contractor"}]}
      """
    Then the response status is 201
    When I GET "/api/relationship-types"
    Then the response JSON has:
      | /0/name               | Employment |
      | /1/name               | Engagement |
      | /1/allowed/0/client   | Employer   |
      | /1/allowed/0/supplier | Contractor |
    When I PUT to "/api/parties/bob/capabilities" with:
      """
      {"yearsQualified": 3}
      """
    And I POST to "/api/parties/acme/roles" with:
      """
      {"type": "Employer"}
      """
    And I remember the response JSON at "/id" as "employer"
    And I POST to "/api/parties/bob/roles" with:
      """
      {"type": "Contractor"}
      """
    Then the response status is 201
    And I remember the response JSON at "/id" as "contractor"

  Scenario: Acme engages Bob, and both see the relationship
    When I POST to "/api/relationships" with:
      """
      {"client": "<employer>", "supplier": "<contractor>", "type": "Engagement"}
      """
    Then the response status is 201
    And the database has 1 row in party_relationship
    When I GET "/api/parties/bob/relationships"
    Then the response JSON at "" has 1 item
    And the response JSON has:
      | /0/type               | Engagement |
      | /0/client/roleType    | Employer   |
      | /0/client/party       | acme       |
      | /0/client/partyName   | Acme Ltd   |
      | /0/supplier/roleType  | Contractor |
      | /0/supplier/partyName | Bob Jones  |
    When I GET "/api/parties/acme/relationships"
    Then the response JSON at "/0/supplier/party" is "bob"

  Scenario: A pair the relationship type doesn't allow is refused
    When I POST to "/api/relationships" with:
      """
      {"client": "<contractor>", "supplier": "<employer>", "type": "Engagement"}
      """
    Then the response is a problem with status 409 saying "Engagement doesn't allow Contractor as client and Employer as supplier"
    And the database has 0 rows in party_relationship
    When I GET "/api/parties/bob/relationships"
    Then the response JSON at "" has 0 items

  Scenario: A party without the qualification can't play the new role
    Given the person "Carol White" with identifier "carol"
    When I PUT to "/api/parties/carol/capabilities" with:
      """
      {"yearsQualified": 1}
      """
    And I POST to "/api/parties/carol/roles" with:
      """
      {"type": "Contractor"}
      """
    Then the response is a problem with status 409 saying "§5.7"
    And the database has 0 rows in party_role where party_id is "carol"
