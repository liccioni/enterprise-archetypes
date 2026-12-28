Feature: Service slots, released by a capacity manager and booked by orders, over the API
  Phase 16b (§8.6–8.7): Acme sells widget installation in two-hour slots. Its capacity manager puts a slot on sale
  only within 14 days of its start, holding later ones back. A sales order books the first slot on sale, waits when
  none is, and is served by the next slot scheduled. A booked slot can be rescheduled and keeps its booking.

  Background:
    Given the organization "Acme Ltd" with identifier "acme"
    And the person "Bob Jones" with identifier "bob"
    And Acme sells widget installation at 45.00
    When I PUT to "/api/products/INSTALL-1/service-inventory" with:
      """
      {"capacityManager": "twoWeeksAhead", "cancellation": {"name": "unpaid", "condition": "NOT paid"}}
      """
    Then the response status is 201
    And the response JSON has:
      | /kind       | SERVICE                                      |
      | /releasedBy | Puts a slot on sale 14 days before it starts |
    And I remember the time 1 day and 0 hours from now as "soon"
    And I remember the time 20 days and 0 hours from now as "later"

  Scenario: Slots more than 14 days away are held back
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<soon>", "minutes": 120, "count": 1}
      """
    Then the response JSON has:
      | /0/serial         | INSTALL-1-0001 |
      | /0/scheduledStart | <soon>         |
      | /0/onSale         | true           |
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<later>", "minutes": 120, "count": 1}
      """
    Then the response JSON at "/0/onSale" is "false"
    When I GET "/api/products/INSTALL-1/stock"
    Then the response JSON has:
      | /available | 1 |
      | /heldBack  | 1 |
      | /reserved  | 0 |

  Scenario: An order books the first slot on sale
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<soon>", "minutes": 120, "count": 2, "everyMinutes": 240}
      """
    And Bob books 1 installation
    Then the response JSON has:
      | /stock/0/state                   | RESERVED       |
      | /stock/0/slots/0/serial          | INSTALL-1-0001 |
      | /stock/0/slots/0/scheduledStart  | <soon>         |
    When I GET "/api/products/INSTALL-1/slots"
    Then the response JSON has:
      | /0/booking/orderId | <order> |
      | /1/booking         | null    |
      | /1/onSale          | true    |

  Scenario: With nothing on sale the order waits, and a new slot serves it
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<later>", "minutes": 120, "count": 1}
      """
    And Bob books 1 installation
    Then the response JSON has:
      | /stock/0/state           | WAITING |
      | /stock/0/waitingPosition | 1       |
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<soon>", "minutes": 120, "count": 1}
      """
    And I GET "/api/orders/<order>"
    Then the response JSON has:
      | /stock/0/state          | RESERVED       |
      | /stock/0/slots/0/serial | INSTALL-1-0002 |

  Scenario: Rescheduling a booked slot keeps the booking
    When I POST to "/api/products/INSTALL-1/slots" with:
      """
      {"start": "<soon>", "minutes": 120, "count": 1}
      """
    And Bob books 1 installation
    And I remember the time 5 days and 0 hours from now as "moved"
    And I remember the time 5 days and 2 hours from now as "movedEnd"
    And I POST to "/api/products/INSTALL-1/slots/INSTALL-1-0001/events" with:
      """
      {"type": "RESCHEDULE", "start": "<moved>", "end": "<movedEnd>"}
      """
    Then the response JSON has:
      | /scheduledStart    | <moved>  |
      | /booking/orderId   | <order>  |
    When I GET "/api/orders/<order>"
    Then the response JSON at "/stock/0/slots/0/scheduledStart" is "<moved>"
