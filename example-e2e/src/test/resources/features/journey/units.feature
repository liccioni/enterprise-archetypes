Feature: Quantity tools, over the API
  Phase 18b (ch 10, §7.24): units the app adds to the library's built-ins, standard conversions between them, the seven
  rounding strategies, money divided by a quantity, and products sold by measure, quoted in any unit they are sold in.

  Scenario: A unit and a conversion are added and a quantity converted
    When I POST to "/api/units" with:
      """
      {"name": "centimetre", "symbol": "cm", "definition": "a hundredth of a metre"}
      """
    Then the response status is 201
    And the database has 1 row in unit
    When I POST to "/api/unit-conversions" with:
      """
      {"source": "cm", "target": "m", "factor": "0.01"}
      """
    Then the response status is 201
    When I GET "/api/quantities/convert?amount=250&from=cm&to=m"
    Then the response JSON has:
      | /converted/amount | 2.5  |
      | /converted/unit   | m    |
      | /factor           | 0.01 |
    When I GET "/api/quantities/convert?amount=1&from=m&to=cm"
    Then the response status is 404

  Scenario Outline: Each rounding strategy rounds 31.725 its own way
    When I GET "/api/rounding?amount=31.725&strategy=<strategy>&<needs>"
    Then the response status is 200
    And the response JSON at "/rounded" is "<rounded>"

    Examples:
      | strategy               | needs                    | rounded |
      | ROUND_UP               | digits=2                 | 31.73   |
      | ROUND_DOWN             | digits=2                 | 31.72   |
      | ROUND                  | digits=2&roundingDigit=5 | 31.73   |
      | ROUND_UP_BY_STEP       | step=0.05                | 31.75   |
      | ROUND_DOWN_BY_STEP     | step=0.05                | 31.7    |
      | ROUND_TOWARDS_POSITIVE | digits=2                 | 31.73   |
      | ROUND_TOWARDS_NEGATIVE | digits=2                 | 31.72   |

  Scenario: Money divided by a quantity is a cost per unit
    When I GET "/api/cost-per-unit?amount=18.37&currency=GBP&quantity=1&unit=man-hour"
    Then the response status is 200
    And the response JSON at "/text" is "£18.37 per man-hour"
    When I GET "/api/cost-per-unit?amount=10&currency=GBP&quantity=0&unit=kg"
    Then the response status is 400

  Scenario: A product sold by the metre is quoted in centimetres
    Given I POST to "/api/units" with:
      """
      {"name": "centimetre", "symbol": "cm"}
      """
    And I POST to "/api/unit-conversions" with:
      """
      {"source": "cm", "target": "m", "factor": "0.01"}
      """
    When I POST to "/api/products" with:
      """
      {"id": "CABLE-1", "name": "Speaker cable", "prices": [{"amount": "3.00", "currency": "GBP"}],
       "measure": {"preferred": "m", "possible": ["cm"]}}
      """
    Then the response status is 201
    And the response JSON at "/prices/0/perUnit" is "£3.00 per m"
    And the database has 1 row in product_type_measure
    When I GET "/api/products/CABLE-1/measured-quote?amount=250&unit=cm"
    Then the response status is 200
    And the response JSON has:
      | /inPreferred/amount | 2.5         |
      | /cost/amount        | 7.5         |
      | /costPerUnit        | £3.00 per m |

  Scenario: A quote in a unit the product isn't sold in is refused
    When I POST to "/api/products" with:
      """
      {"id": "CABLE-1", "name": "Speaker cable", "prices": [{"amount": "3.00", "currency": "GBP"}],
       "measure": {"preferred": "m", "possible": []}}
      """
    And I GET "/api/products/CABLE-1/measured-quote?amount=2&unit=kg"
    Then the response status is 400
