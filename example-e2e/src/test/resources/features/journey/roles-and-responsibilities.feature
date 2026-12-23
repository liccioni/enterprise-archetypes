Feature: Roles and responsibilities, over the API
  Acme employs Alice. The Employee role has requirements (§5.7) and comes with responsibilities (§5.8): keeping
  timesheets always, reviewing juniors only for those senior enough. Requirements are checked against the party's
  recorded capabilities (§5.9); a responsibility is assessed against an outcome.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Alice Smith" with identifier "alice"
    When I POST to "/api/role-types" with:
      """
      {"name": "Employer", "description": "employs people", "playedBy": ["ORGANIZATION"]}
      """
    Then the response status is 201
    When I POST to "/api/role-types" with:
      """
      {"name": "Employee", "description": "works for an employer", "playedBy": ["PERSON"],
       "requirements": {"name": "adult", "condition": "age >= 18"},
       "mandatory": [{"name": "Keep timesheets", "description": "fill in the week's timesheet by Friday",
                      "conditions": {"name": "on time", "condition": "timesheetsLate = 0"}}],
       "optional": [{"name": "Review juniors", "description": "review each junior's work twice a year",
                     "conditions": {"name": "enough reviews", "condition": "reviewsDone >= 4"},
                     "requirements": {"name": "senior", "condition": "seniority >= 3"}}]}
      """
    Then the response status is 201
    When I POST to "/api/relationship-types" with:
      """
      {"name": "Employment", "description": "a person works for an organization",
       "allowed": [{"client": "Employer", "supplier": "Employee"}]}
      """
    Then the response status is 201

  Scenario: The role types are defined and stored
    When I GET "/api/role-types/Employee"
    Then the response JSON has:
      | /playedBy/0          | PERSON          |
      | /mandatory/0/name    | Keep timesheets |
      | /optional/0/name     | Review juniors  |
    And the database has 2 rows in party_role_type_responsibility
    When I GET "/api/relationship-types/Employment"
    Then the response JSON at "/allowed/0/supplier" is "Employee"

  Scenario: Alice is given the Employee role with its mandatory responsibility
    When I PUT to "/api/parties/alice/capabilities" with:
      """
      {"age": 34, "seniority": 5}
      """
    Then the response status is 200
    And the database has 1 row in party_capabilities where party_id is "alice"
    When I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    Then the response status is 201
    And the response JSON has:
      | /type                         | Employee        |
      | /responsibilities/0/name      | Keep timesheets |
      | /responsibilities/0/mandatory | true            |
    And the database has 1 row in assigned_responsibility

  Scenario: A party under age can't be an employee
    When I PUT to "/api/parties/alice/capabilities" with:
      """
      {"age": 16}
      """
    And I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    Then the response is a problem with status 409 saying "§5.7"
    And the database has 0 rows in party_role

  Scenario: Without a recorded age the requirement can't be checked
    When I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    Then the response is a problem with status 409 saying "no fact 'age'"

  Scenario: Alice is given reviewing juniors once, and assessed against outcomes
    When I PUT to "/api/parties/alice/capabilities" with:
      """
      {"age": 34, "seniority": 5}
      """
    And I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    And I remember the response JSON at "/id" as "role"
    And I POST to "/api/roles/<role>/responsibilities" with:
      """
      {"name": "Review juniors", "signedBy": "acme", "reason": "annual review"}
      """
    Then the response status is 201
    And the response JSON at "/signedBy" is "acme"
    And the database has 2 rows in assigned_responsibility
    When I POST to "/api/roles/<role>/responsibilities" with:
      """
      {"name": "Review juniors"}
      """
    Then the response is a problem with status 400 saying "already has responsibility Review juniors"
    When I POST to "/api/roles/<role>/responsibilities" with:
      """
      {"name": "Fly planes"}
      """
    Then the response is a problem with status 409 saying "§5.8"
    When I POST to "/api/roles/<role>/responsibilities/Review juniors/assessment" with:
      """
      {"reviewsDone": 4}
      """
    Then the response JSON at "/satisfied" is "true"
    When I POST to "/api/roles/<role>/responsibilities/Review juniors/assessment" with:
      """
      {"reviewsDone": 3}
      """
    Then the response JSON at "/satisfied" is "false"

  Scenario: A junior can't be given reviewing juniors
    When I PUT to "/api/parties/alice/capabilities" with:
      """
      {"age": 20, "seniority": 1}
      """
    And I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    And I remember the response JSON at "/id" as "role"
    And I POST to "/api/roles/<role>/responsibilities" with:
      """
      {"name": "Review juniors"}
      """
    Then the response is a problem with status 409 saying "requirements not met"

  Scenario: Acme employs Alice
    When I PUT to "/api/parties/alice/capabilities" with:
      """
      {"age": 34}
      """
    And I POST to "/api/parties/acme/roles" with:
      """
      {"type": "Employer"}
      """
    And I remember the response JSON at "/id" as "employer"
    And I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Employee"}
      """
    And I remember the response JSON at "/id" as "employee"
    And I POST to "/api/relationships" with:
      """
      {"client": "<employer>", "supplier": "<employee>", "type": "Employment"}
      """
    Then the response status is 201
    And the database has 1 row in party_relationship
    When I GET "/api/parties/alice/roles"
    Then the response JSON at "/0/relationships/0/type" is "Employment"
