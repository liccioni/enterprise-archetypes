Feature: A party's full details
  A party is added with everything the archetype holds (§4.4–4.22): its names, registered identifiers, addresses
  and preferences. Responses show its names, identifiers and addresses; preferences are checked in the stored rows.

  Scenario: A person is added with every detail, and each one is stored
    When I POST to "/api/parties" with:
      """
      {
        "id": "alice",
        "kind": "PERSON",
        "givenName": "Alice", "familyName": "Smith",
        "prefixes": ["Dr"], "middleNames": ["Mary"], "suffixes": ["PhD"], "preferredName": "Ali",
        "nameUses": ["legal"],
        "otherNames": [
          {"givenName": "Alice", "familyName": "Jones", "nameUses": ["maiden"],
           "validFrom": "2000-01-01T00:00:00Z", "validTo": "2010-06-30T00:00:00Z"}
        ],
        "gender": "FEMALE", "dateOfBirth": "1985-03-14",
        "description": "our best customer",
        "registeredIdentifiers": [
          {"identifier": "AB123456C", "type": "NINO", "registrationAuthority": "HMRC", "validFrom": "2003-04-01T00:00:00Z"}
        ],
        "addresses": [
          {"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "city": "Manchester", "regionOrState": "Greater Manchester",
           "zipOrPostCode": "M1 1AA", "country": "GB", "uses": ["home", "delivery"]},
          {"kind": "TELECOM", "countryCode": "44", "nationalDirectDialingPrefix": "0", "areaCode": "161",
           "number": "4960123", "extension": "12", "physicalType": "mobile", "uses": ["work"]},
          {"kind": "EMAIL", "emailAddress": "alice@example.com", "uses": ["billing"]},
          {"kind": "WEB_PAGE", "url": "https://alice.example", "uses": ["blog"], "validTo": "2030-01-01T00:00:00Z"}
        ],
        "preferences": [
          {"type": {"name": "meal", "description": "served on a flight",
                    "options": [{"name": "vegetarian", "description": "no meat or fish"}, {"name": "vegan"}],
                    "thing": {"kind": "ProductIdentifier", "identifier": "FLIGHT-123"}},
           "option": "vegan", "weight": {"amount": "8.5", "unit": "one"}},
          {"type": {"name": "contact by", "options": [{"name": "email"}]}, "option": "email"}
        ]
      }
      """
    Then the response status is 201
    And the response JSON has:
      | /id                             | alice     |
      | /name                           | Ali       |
      | /registeredIdentifiers/0/type   | NINO      |
      | /addresses/0/text               | 2 Mill Road, Manchester, Greater Manchester, M1 1AA, GB |
      | /addresses/1/text               | +44 0 161 4960123 ext. 12 |
      | /addresses/2/text               | alice@example.com |
      | /addresses/3/kind               | WEB_PAGE  |
      | /addresses/3/text               | https://alice.example |
      | /addresses/3/validTo            | 2030-01-01T00:00:00Z |
    And the response JSON at "/addresses/0/uses" has 2 items
    And the response JSON at "" has 6 items
    And the stored party "alice" has gender "FEMALE"
    And the stored party "alice" has date_of_birth "1985-03-14"
    And the database has 2 rows in party_person_name where party_id is "alice"
    And the database has 1 row in party_person_name where family_name is "Jones"
    And the database has 4 rows in party_address where party_id is "alice"
    And the database has 1 row in party_address where city is "Manchester"
    And the database has 1 row in party_address where email_address is "alice@example.com"
    And the database has 1 row in party_registered_identifier where identifier is "AB123456C"
    And the stored party "alice" has preferences containing "vegan"

  Scenario Outline: A person is found by any of their names
    Given a person "Alice Smith" known also as "Alice Jones" and preferred as "Ali"
    When I GET "/api/parties?name=<name>"
    Then the response JSON at "" has 1 item
    And the response JSON at "/0/id" is "alice"

    Examples:
      | name        |
      | alice smith |
      | Alice Jones |
      | ALI         |

  Scenario: An organization is added with other names and found by any of them
    When I POST to "/api/parties" with:
      """
      {"kind": "ORGANIZATION", "name": "Acme Ltd", "nameUse": "legal",
       "otherNames": [{"name": "Widgets Direct", "nameUse": "trading"}],
       "registeredIdentifiers": [{"identifier": "01234567", "type": "company number",
                                  "registrationAuthority": "Companies House"}]}
      """
    Then the response status is 201
    When I remember the response JSON at "/id" as "acme"
    And I GET "/api/parties?name=widgets direct"
    Then the response JSON at "/0/id" is "<acme>"
    And the database has 2 rows in party_organization_name where party_id is "<acme>"

  Scenario: Parties are found by an identifier and the authority that issued it (§4.7)
    Given an organization "Acme Ltd" registered as "01234567" by "Companies House"
    And an organization "Acme Holdings" registered as "01234567" by "Registro Mercantil"
    When I GET "/api/parties?registeredIdentifier=01234567&registrationAuthority=Companies House"
    Then the response JSON at "" has 1 item
    And the response JSON at "/0/name" is "Acme Ltd"
    When I GET "/api/parties?registeredIdentifier=01234567"
    Then the response is a problem with status 400 saying "registrationAuthority is required"

  Scenario: A search needs a name or a registered identifier, not both
    When I GET "/api/parties?name=Acme Ltd&registeredIdentifier=01234567"
    Then the response is a problem with status 400 saying "give exactly one of name or registeredIdentifier"
    When I GET "/api/parties"
    Then the response is a problem with status 400 saying "give exactly one of name or registeredIdentifier"

  Scenario Outline: Details the archetype refuses are a bad request, and nothing is stored
    When I POST to "/api/parties" with:
      """
      {"kind": "PERSON", "familyName": "Smith", <detail>}
      """
    Then the response status is 400
    And the database has 0 rows in party

    Examples:
      | detail                                                                                       |
      | "addresses": [{"kind": "GEOGRAPHIC", "lines": [], "country": "GB"}]                          |
      | "addresses": [{"kind": "GEOGRAPHIC", "lines": ["1 Road"], "country": "XX"}]                  |
      | "addresses": [{"kind": "TELECOM", "number": " "}]                                            |
      | "addresses": [{"kind": "PIGEON"}]                                                            |
      | "gender": "UNKNOWN"                                                                          |
      | "registeredIdentifiers": [{"identifier": "1", "registrationAuthority": "HMRC", "validFrom": "2030-01-01T00:00:00Z", "validTo": "2020-01-01T00:00:00Z"}] |
      | "preferences": [{"type": {"name": "meal", "options": [{"name": "vegan"}]}, "option": "halal"}] |
      | "preferences": [{"type": {"name": "meal", "options": [{"name": "a"}, {"name": "a"}]}, "option": "a"}] |
      | "preferences": [{"type": {"name": "x", "options": [{"name": "y"}]}, "option": "y", "weight": {"amount": "1", "unit": "furlong"}}] |
      | "preferences": [{"type": {"name": "x", "options": [{"name": "y"}], "thing": {"kind": "Mystery", "identifier": "m"}}, "option": "y"}] |

  Scenario: A party is deleted, and its identifier is never used again (§4.6)
    Given a person "Alice Smith" known also as "Alice Jones" and preferred as "Ali"
    When I DELETE "/api/parties/alice"
    Then the response status is 204
    And the database has 0 rows in party
    And the database has 1 row in retired_party_identifier where id is "alice"
    When I GET "/api/parties/alice"
    Then the response status is 404
    When I DELETE "/api/parties/alice"
    Then the response is a problem with status 404 saying "no party alice"
    When I POST to "/api/parties" with:
      """
      {"id": "alice", "kind": "PERSON", "familyName": "Again"}
      """
    Then the response is a problem with status 409 saying "§4.6"

  Scenario: Two parties can't share an identifier (§4.6)
    Given a person "Alice Smith" known also as "Alice Jones" and preferred as "Ali"
    When I POST to "/api/parties" with:
      """
      {"id": "alice", "kind": "ORGANIZATION", "name": "Alice Ltd"}
      """
    Then the response is a problem with status 409 saying "§4.6"
    And the database has 1 row in party
