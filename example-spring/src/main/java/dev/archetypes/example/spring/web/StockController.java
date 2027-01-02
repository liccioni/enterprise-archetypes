package dev.archetypes.example.spring.web;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.example.persistence.web.Facts;
import dev.archetypes.example.persistence.web.NewRuleText;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.inventory.CapacityManagers;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.RestockPolicy;
import dev.archetypes.order.OrderManager;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** A product's stock (Phase 16, §8.2–8.5): start tracking it, see it, add to it. */
@RestController
@RequestMapping("/api/products/{id}")
class StockController {

    static final int MOST_AT_ONCE = 1000;

    private final Inventory inventory;
    private final ProductCatalog catalog;
    private final OrderManager orders;
    private final OrderStock orderStock;
    private final CapacityManagers capacityManagers;

    StockController(Inventory inventory, ProductCatalog catalog, OrderManager orders, OrderStock orderStock,
            CapacityManagers capacityManagers) {
        this.capacityManagers = capacityManagers;
        this.inventory = inventory;
        this.catalog = catalog;
        this.orders = orders;
        this.orderStock = orderStock;
    }

    @GetMapping("/stock")
    @Transactional
    StockView stock(@PathVariable String id) {
        ProductIdentifier product = product(id).id();
        Instant now = Instant.now();
        orderStock.serveWaitingList(product, now); // slots released since the last look go to whoever waits
        return StockView.of(inventory, orders, capacityManagers, product, now);
    }

    /**
     * Starts tracking {@code id}'s stock with the given rules.
     *
     * @throws RuleViolationException (409) if the product is already tracked
     */
    @PutMapping("/inventory")
    @Transactional
    ResponseEntity<StockView> track(@PathVariable String id, @RequestBody NewInventory request) {
        ProductType type = product(id);
        if (inventory.findInventoryEntry(type.id()).isPresent()) {
            throw new RuleViolationException("§8.4", id + " is already tracked");
        }
        RestockPolicy restock = request.restock() == null ? null : new RestockPolicy(ruleSet(request.restock()),
                request.restockContext() == null ? RuleContext.named("restock levels of " + id)
                        : Facts.fromJson(request.restockContext(), "restock levels of " + id));
        inventory.addInventoryEntry(new InventoryEntry(type, ruleSet(request.availability()),
                ruleSet(request.cancellation()), restock));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/products/{id}/stock").buildAndExpand(id).toUri();
        return ResponseEntity.created(location).body(StockView.of(inventory, orders, capacityManagers, type.id(), Instant.now()));
    }

    /** Adds {@code count} new instances, numbered after the product's highest serial number. */
    @PostMapping("/stock")
    @Transactional
    StockView add(@PathVariable String id, @RequestBody NewStock request) {
        ProductType type = product(id);
        if (inventory.findInventoryEntry(type.id()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, id + " isn't tracked");
        }
        if (inventory.findServiceInventoryEntry(type.id()).isPresent()) {
            throw new RuleViolationException("§8.6", id + " is a service: schedule slots instead");
        }
        if (request.count() < 1 || request.count() > MOST_AT_ONCE) {
            throw new IllegalArgumentException("count must be from 1 to " + MOST_AT_ONCE + ": " + request.count());
        }
        orderStock.addInstances(type.id(), request.count(), Instant.now());
        return StockView.of(inventory, orders, capacityManagers, type.id(), Instant.now());
    }

    private ProductType product(String id) {
        return catalog.findProductTypeByProductIdentifier(new ProductIdentifier(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no product " + id));
    }

    static RuleSet ruleSet(NewRuleText rule) {
        if (rule == null) {
            return null;
        }
        String name = Requests.required(rule.name(), "name");
        return RuleSet.of(name, RuleParser.parse(name, Requests.required(rule.condition(), "condition")));
    }
}
