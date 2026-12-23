Feature: Addresses, over the API
  A party's addresses (§4.11–4.15): postal, phone, email or web page, each with what it is used for. They can be
  given when the party is added or added to it later (§4.13), and an order needs a postal address for each of its
  parties (§9.5).

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And Acme lists the widget at 2.50, or 2.25 for 10 or more

  Scenario: A party is added with a postal address, a phone number and an email address
    When I POST to "/api/parties" with:
      """
      {"id": "carol", "kind": "PERSON", "givenName": "Carol", "familyName": "Diaz",
       "addresses": [
         {"kind": "GEOGRAPHIC", "lines": ["5 Canal Street"], "city": "Manchester", "zipOrPostCode": "M1 3HE",
          "country": "GB", "uses": ["home"]},
         {"kind": "TELECOM", "countryCode": "44", "nationalDirectDialingPrefix": "0", "areaCode": "161",
          "number": "4960999", "uses": ["home"]},
         {"kind": "EMAIL", "emailAddress": "carol@example.com", "uses": ["home"]}]}
      """
    Then the response status is 201
    And the response JSON has:
      | /addresses/0/text | 5 Canal Street, Manchester, M1 3HE, GB |
      | /addresses/1/text | +44 0 161 4960999                      |
      | /addresses/2/text | carol@example.com                      |
    And the database has 3 rows in party_address where party_id is "carol"

  Scenario: An address is added to a party, once
    When I POST to "/api/parties/acme/addresses" with:
      """
      {"kind": "WEB_PAGE", "url": "https://acme.example", "uses": ["marketing"], "validFrom": "2027-01-01T00:00:00Z"}
      """
    Then the response status is 201
    And the response JSON at "/addresses" has 3 items
    And the response JSON has:
      | /addresses/2/kind      | WEB_PAGE             |
      | /addresses/2/text      | https://acme.example |
      | /addresses/2/validFrom | 2027-01-01T00:00:00Z |
    And the database has 3 rows in party_address where party_id is "acme"
    When I POST to "/api/parties/acme/addresses" with:
      """
      {"kind": "WEB_PAGE", "url": "https://acme.example", "uses": ["marketing"], "validFrom": "2027-01-01T00:00:00Z"}
      """
    Then the response is a problem with status 400 saying "party acme already has this address"
    And the database has 3 rows in party_address where party_id is "acme"

  Scenario: An address for an unknown party is not found
    When I POST to "/api/parties/nobody/addresses" with:
      """
      {"kind": "EMAIL", "emailAddress": "nobody@example.com", "uses": ["home"]}
      """
    Then the response is a problem with status 404 saying "no party nobody"

  Scenario: A party with no postal address can be ordered for once it has one
    When I POST to "/api/parties" with:
      """
      {"id": "dan", "kind": "PERSON", "givenName": "Dan", "familyName": "Evans",
       "addresses": [{"kind": "EMAIL", "emailAddress": "dan@example.com", "uses": ["home"]}]}
      """
    And I POST to "/api/orders" with:
      """
      {"kind": "SALES", "salesChannel": "web",
       "parties": {"VENDOR": "acme", "PAYMENT_RECEIVER": "acme", "ORDER_INITIATOR": "dan", "PURCHASER": "dan"},
       "orderReceiver": "dan",
       "lines": [{"productType": "WIDGET-1", "quantity": 2, "taxes": [{"type": "VAT", "rate": "20"}]}]}
      """
    Then the response is a problem with status 400 saying "party dan has no postal address"
    And the database has 0 rows in orders
    When I POST to "/api/parties/dan/addresses" with:
      """
      {"kind": "GEOGRAPHIC", "lines": ["9 Station Road"], "city": "Leeds", "country": "GB", "uses": ["home"]}
      """
    Then the response status is 201
    And the response JSON at "/addresses/1/kind" is "GEOGRAPHIC"
    When I POST to "/api/orders" with:
      """
      {"kind": "SALES", "salesChannel": "web",
       "parties": {"VENDOR": "acme", "PAYMENT_RECEIVER": "acme", "ORDER_INITIATOR": "dan", "PURCHASER": "dan"},
       "orderReceiver": "dan",
       "lines": [{"productType": "WIDGET-1", "quantity": 2, "taxes": [{"type": "VAT", "rate": "20"}]}]}
      """
    Then the response status is 201
    And the response JSON at "/parties/PURCHASER/name" is "Dan Evans"
    And the database has 1 row in orders
