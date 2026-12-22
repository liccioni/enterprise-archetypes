Feature: The demo page
  The page at / is a static file over the API (Phase 8).

  Scenario: The root serves the demo page
    When I GET "/"
    Then the response status is 200
    And the response header "Content-Type" ends with "UTF-8"
