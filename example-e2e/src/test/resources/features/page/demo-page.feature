Feature: The back office
  The page at / is the back office (Phase 14), a static app over the API. It routes on the client, so a path such as
  /orders/anything is answered with the same page. The old demo page is gone.

  Scenario: The root serves the app
    When I GET "/"
    Then the response status is 200
    And the response header "Content-Type" ends with "UTF-8"

  Scenario: A client route serves the app
    When I GET "/orders/anything"
    Then the response status is 200
    And the response header "Content-Type" starts with "text/html"

  Scenario: The old demo page is gone
    When I GET "/legacy.html"
    Then the response status is 404
