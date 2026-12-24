Feature: Customer service cases, over the API
  A customer raises a case with a customer service representative (§6.6): the case has threads of communications,
  each from one party's address to the other's, and communications can have actions with outcomes (§6.7).

  Background:
    Given the widget sale has been recorded
    When I POST to "/api/role-types" with:
      """
      {"name": "Customer", "description": "buys, or may buy, goods or services", "playedBy": ["PERSON", "ORGANIZATION"]}
      """
    Then the response status is 201
    When I POST to "/api/role-types" with:
      """
      {"name": "Customer service representative", "description": "deals with customers for the business",
       "playedBy": ["PERSON"]}
      """
    Then the response status is 201
    When I POST to "/api/parties" with:
      """
      {"id": "alice", "kind": "PERSON", "givenName": "Alice", "familyName": "Smith",
       "addresses": [{"kind": "TELECOM", "countryCode": "44", "areaCode": "161", "number": "4960555",
                      "uses": ["work"]}]}
      """
    Then the response status is 201
    When I POST to "/api/parties/bob/roles" with:
      """
      {"type": "Customer"}
      """
    And I remember the response JSON at "/id" as "bob as customer"
    When I POST to "/api/parties/alice/roles" with:
      """
      {"type": "Customer service representative"}
      """
    And I remember the response JSON at "/id" as "alice as representative"
    When I POST to "/api/cases" with:
      """
      {"title": "Widgets arrived late", "briefDescription": "Bob's order of 12 widgets",
       "raisedBy": "<bob as customer>", "caseManager": "<alice as representative>", "priority": "high",
       "topicName": "delivery", "topicDescription": "When the widgets arrived",
       "first": {"supplier": "<bob as customer>", "client": "<alice as representative>", "channel": "PHONE",
                 "content": "My 12 widgets came a week late."}}
      """
    Then the response status is 201
    And I remember the response JSON at "/id" as "case"

  Scenario: The case is listed and read back
    When I GET "/api/cases"
    Then the response status is 200
    And the response JSON at "" has 1 item
    And the response JSON has:
      | /0/id                  | <case>               |
      | /0/title               | Widgets arrived late |
      | /0/priority            | high                 |
      | /0/raisedBy/partyName  | Bob Jones            |
      | /0/caseManager/type    | Customer service representative |
      | /0/open                | true                 |
      | /0/threads             | 1                    |
    When I GET "/api/cases/<case>"
    Then the response status is 200
    And the response JSON has:
      | /title                                       | Widgets arrived late            |
      | /threads/0/topicName                         | delivery                        |
      | /threads/0/open                              | true                            |
      | /threads/0/communications/0/content          | My 12 widgets came a week late. |
      | /threads/0/communications/0/from             | +44 0 161 4960123               |
      | /threads/0/communications/0/to               | +44 161 4960555                 |
      | /threads/0/communications/0/initiatedByCustomerSide | true                     |
      | /threads/0/communications/0/client/partyName | Alice Smith                     |
      | /threads/0/communications/0/dateSent         | null                            |
