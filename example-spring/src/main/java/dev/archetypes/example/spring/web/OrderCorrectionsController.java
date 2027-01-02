package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.ReturnedItem;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Corrections to events already in an order's trail (Phase 17), which the library records in place rather than as new
 * events: items rejected from a despatch or delivery (§9.18–9.19), a delivery line assessed, and items returned after a
 * cancellation or a line amendment. Each answers with the corrected order.
 */
@RestController
@RequestMapping("/api/orders/{id}")
class OrderCorrectionsController {

    /** Rejects {@code count} items on a line of the despatch or delivery whose identifier is {@code event}. */
    record NewRejection(String event, String line, int count, String reason) {}

    /** Marks a line of the delivery whose identifier is {@code event} as checked. */
    record NewAssessment(String event, String line) {}

    /** Items returned after the cancellation or line amendment at index {@code event} of the order's history. */
    record NewReturn(Integer event, List<NewReturnedItem> items) {}

    record NewReturnedItem(String line, String reason) {}

    private final OrderManager orders;
    private final OrderStock stock;

    OrderCorrectionsController(OrderManager orders, OrderStock stock) {
        this.orders = orders;
        this.stock = stock;
    }

    @PostMapping("/rejections")
    @Transactional
    OrderView reject(@PathVariable String id, @RequestBody NewRejection request) {
        if (request.count() < 1) {
            throw new IllegalArgumentException("count must be at least 1: " + request.count());
        }
        Order order = find(id);
        stock.refuseRejection(order, lineId(request.line()));
        return view(orders.rejectItems(order.id(), Requests.required(request.event(), "event"),
                lineId(request.line()), Collections.nCopies(request.count(), new RejectedItem(request.reason()))));
    }

    @PostMapping("/assessments")
    @Transactional
    OrderView assess(@PathVariable String id, @RequestBody NewAssessment request) {
        Order order = find(id);
        return view(orders.markAssessed(order.id(), Requests.required(request.event(), "event"),
                lineId(request.line())));
    }

    @PostMapping("/returns")
    @Transactional
    OrderView recordReturns(@PathVariable String id, @RequestBody NewReturn request) {
        Order order = find(id);
        int index = Requests.required(request.event(), "event");
        List<OrderEvent> events = order.events();
        if (index < 0 || index >= events.size()) {
            throw new NoSuchElementException("order " + id + " has no event at index " + index);
        }
        List<ReturnedItem> items = (request.items() == null ? List.<NewReturnedItem>of() : request.items()).stream()
                .map(item -> new ReturnedItem(lineId(item.line()), item.reason())).toList();
        OrderEvent event = events.get(index);
        if (event instanceof CancelEvent cancellation) {
            return view(orders.returnItems(order.id(), cancellation, items));
        }
        if (event instanceof AmendOrderLineEvent amendment) {
            return view(orders.returnItems(order.id(), amendment, items));
        }
        throw new IllegalArgumentException("items are returned after a cancellation or a line amendment, not after "
                + OrderHistory.of(order).get(index).summary());
    }

    /** No such order, event, or line: the thing the request names isn't there. */
    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    private Order find(String id) {
        return orders.findOrder(new OrderIdentifier(id))
                .orElseThrow(() -> new NoSuchElementException("no order " + id));
    }

    private OrderView view(Order order) {
        return OrderView.of(order, stock.stockOf(order));
    }

    private static OrderLineIdentifier lineId(String line) {
        return new OrderLineIdentifier(Requests.required(line, "line"));
    }
}
