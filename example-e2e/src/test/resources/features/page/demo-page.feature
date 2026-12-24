Feature: The demo page
  The page at / is a static file over the API (Phase 8); since Phase 14 it is the back office, which routes on the
  client, so a path such as /orders/anything is answered with the same page.

  Scenario: The root serves the demo page
    When I GET "/"
    Then the response status is 200
    And the response header "Content-Type" ends with "UTF-8"

  Scenario: A client route serves the app
    When I GET "/orders/anything"
    Then the response status is 200
    And the response header "Content-Type" starts with "text/html"
