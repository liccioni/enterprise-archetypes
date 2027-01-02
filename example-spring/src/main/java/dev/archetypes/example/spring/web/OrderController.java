package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.example.spring.inventory.OrderStockTrigger;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.order.OrderEvent;
import org.springframework.transaction.annotation.Transactional;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.party.PartyManager;
import dev.archetypes.product.ProductCatalog;
import java.net.URI;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Orders (§9.3) through {@link OrderManager}: drafted from a {@link NewOrder}, moved through their lifecycle by
 * {@link NewOrderEvent}s (§9.10), and read back. An event the order refuses is a 409, and the stored order is left
 * as it was.
 */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    private final OrderManager orders;
    private final PartyManager parties;
    private final ProductCatalog catalog;
    private final CurrencyRegistry currencies;

    private final OrderStock stock;
    private final OrderStockTrigger trigger;
    private final CurrencyConverter converter;

    OrderController(OrderManager orders, PartyManager parties, ProductCatalog catalog, CurrencyRegistry currencies,
            OrderStock stock, OrderStockTrigger trigger, CurrencyConverter converter) {
        this.orders = orders;
        this.parties = parties;
        this.catalog = catalog;
        this.currencies = currencies;
        this.stock = stock;
        this.trigger = trigger;
        this.converter = converter;
    }

    /** Orders newest first, or only those in which {@code partyId} plays a role among the order's parties. */
    @GetMapping
    List<OrderSummaryView> list(@RequestParam(required = false) String partyId) {
        return orders.findOrders(ValidityPeriod.ALWAYS).stream()
                .filter(order -> partyId == null || order.parties().values().stream()
                        .anyMatch(summary -> summary.identifier() != null
                                && summary.identifier().identifier().equals(partyId)))
                .sorted(Comparator.comparing(Order::dateCreated).reversed()
                        .thenComparing(order -> order.id().identifier()))
                .map(OrderSummaryView::of)
                .toList();
    }

    @PostMapping
    @Transactional
    ResponseEntity<OrderView> add(@RequestBody NewOrder request) {
        Order order = request.toOrder(parties, catalog, Instant.now());
        orders.addOrder(order);
        trigger.orderAdded(order);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(order.id().identifier()).toUri();
        return ResponseEntity.created(location).body(OrderView.of(order, stock.stockOf(order)));
    }

    /**
     * Processes the event and applies it to stock in one transaction: if stock refuses it (a 409), the order is left as
     * it was (Phase 16).
     */
    @PostMapping("/{id}/events")
    @Transactional
    OrderView process(@PathVariable String id, @RequestBody NewOrderEvent request) {
        OrderIdentifier orderId = new OrderIdentifier(id);
        Order before = orders.findOrder(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no order " + id));
        Instant now = Instant.now();
        OrderEvent event = request.toEvent(currencies, now, before, parties, catalog);
        Order after;
        try {
            after = orders.process(orderId, event);
        } catch (NoSuchElementException e) { // the event names a line or role the order lacks
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
        trigger.eventProcessed(before, after, event, now);
        return OrderView.of(after, stock.stockOf(after));
    }

    /** The order, and with {@code currency} its totals in that currency too (Phase 18a). */
    @GetMapping("/{id}")
    @Transactional
    OrderView find(@PathVariable String id, @RequestParam(required = false) String currency) {
        Order order = orders.findOrder(new OrderIdentifier(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no order " + id));
        stock.serveWaitingFor(order, Instant.now()); // a slot released since the last look may be this order's
        OrderView.ConvertedTotals converted = null;
        if (currency != null) {
            Currency target = Requests.currency(currencies, currency);
            if (OrderView.priced(order) && order.total().currency().equals(target)) {
                throw new IllegalArgumentException("the order is already in " + currency);
            }
            converted = OrderView.ConvertedTotals.of(order, target, converter);
        }
        return OrderView.of(order, stock.stockOf(order), converted);
    }
}
