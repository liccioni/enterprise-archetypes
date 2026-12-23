Feature: The rule playground, over the API
  Rules (ch 12) written as text are read into their terms (§12.16), and a rule set is evaluated against facts with
  each rule's reasons: the value every term left, or the override that set the rule's result (§12.20). Rule sets can
  be saved under a unique name, reopened and deleted.

  Scenario: A rule written as text is read into its terms
    When I POST to "/api/rules/parse" with:
      """
      {"name": "bigMember", "condition": "isMember AND quantityOrdered >= 10"}
      """
    Then the response status is 200
    And the response JSON at "/terms" has 5 items
    And the response JSON has:
      | /terms/0/name     | isMember                 |
      | /terms/2/value    | 10                       |
      | /terms/3/operator | GREATER_THAN_OR_EQUAL_TO |
      | /terms/4/operator | AND                      |

  Scenario: A syntax error says where it is
    When I POST to "/api/rules/parse" with:
      """
      {"name": "broken", "condition": "isMember AND"}
      """
    Then the response is a problem with status 400 saying "at column 13"
    And the response JSON at "/column" is "13"

  Scenario: A rule set is evaluated, with the value each term left
    When I POST to "/api/rules/evaluate" with:
      """
      {"ruleSet": {"name": "weekday member", "rules": [
         {"name": "member", "terms": [{"type": "proposition", "name": "isMember"},
           {"type": "proposition", "name": "isWeekend"}, {"type": "operator", "operator": "NOT"},
           {"type": "operator", "operator": "AND"}]},
         {"name": "big", "terms": [{"type": "variable", "name": "quantityOrdered"},
           {"type": "number", "value": "10"}, {"type": "operator", "operator": "GREATER_THAN_OR_EQUAL_TO"}]}]},
       "context": {"name": "today", "elements": [
         {"type": "proposition", "name": "isMember", "value": true},
         {"type": "proposition", "name": "isWeekend", "value": true},
         {"type": "number", "name": "quantityOrdered", "value": "12"}]}}
      """
    Then the response status is 200
    And the response JSON has:
      | /result                 | false |
      | /rules/0/value          | false |
      | /rules/0/steps/1/value  | true  |
      | /rules/0/steps/2/value  | false |
      | /rules/0/override       | null  |
      | /rules/1/value          | true  |
      | /rules/1/steps/0/value  | 12    |
      | /rules/1/steps/1/value  | 10    |
      | /rules/1/steps/2/value  | true  |

  Scenario: An overridden rule is reported and not evaluated, so its facts may be missing
    When I POST to "/api/rules/evaluate" with:
      """
      {"ruleSet": {"name": "weekday member", "rules": [
         {"name": "member", "terms": [{"type": "proposition", "name": "isMember"}]}],
        "ruleOverrides": [{"ruleName": "member", "override": true, "why": "trial week",
          "when": "2026-12-23T09:00:00Z", "raisedBy": {"partyIdentifier": "acme", "when": "2026-12-23T09:00:00Z"}}]},
       "context": {"name": "today", "elements": []}}
      """
    Then the response status is 200
    And the response JSON has:
      | /result                   | true       |
      | /rules/0/override/why     | trial week |
      | /rules/0/override/raisedBy | acme      |
      | /rules/0/steps            | null       |

  Scenario: A missing fact is refused
    When I POST to "/api/rules/evaluate" with:
      """
      {"ruleSet": {"name": "s", "rules": [{"name": "member", "terms": [{"type": "proposition", "name": "isMember"}]}]},
       "context": {"name": "today", "elements": []}}
      """
    Then the response is a problem with status 422 saying "isMember"
    And the response JSON at "/fact" is "isMember"

  Scenario: A rule set is saved, listed, reopened, kept to its own name and deleted
    When I GET "/api/rule-sets"
    Then the response JSON at "" has 2 items
    When I POST to "/api/rule-sets" with:
      """
      {"ruleSet": {"name": "trial", "rules": [{"name": "member", "terms": [{"type": "proposition", "name": "isMember"}]}]}}
      """
    Then the response status is 201
    And the database has 3 rows in saved_rule_set
    When I remember the response JSON at "/id" as "trial id"
    And I GET "/api/rule-sets/<trial id>"
    Then the response JSON has:
      | /name                      | trial    |
      | /ruleSet/rules/0/terms/0/name | isMember |
    When I PUT to "/api/rule-sets/<trial id>" with:
      """
      {"ruleSet": {"name": "volume discount", "rules": [{"name": "member", "terms": [{"type": "proposition", "name": "isMember"}]}]}}
      """
    Then the response is a problem with status 409 saying "a rule set named volume discount is already saved"
    When I DELETE "/api/rule-sets/<trial id>"
    Then the response status is 204
    And the database has 2 rows in saved_rule_set
    When I GET "/api/rule-sets/<trial id>"
    Then the response is a problem with status 404 saying "no rule set"
