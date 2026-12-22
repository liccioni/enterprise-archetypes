package dev.archetypes.example.spring.web;

import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Orders (§9.3), read through {@link OrderManager}; not written over HTTP. */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    private final OrderManager orders;

    OrderController(OrderManager orders) {
        this.orders = orders;
    }

    @GetMapping("/{id}")
    OrderView find(@PathVariable String id) {
        return orders.findOrder(new OrderIdentifier(id)).map(OrderView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no order " + id));
    }
}
