package dev.archetypes.example.spring.web;

import dev.archetypes.common.Preconditions;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.example.spring.product.JpaProductCatalog;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Stream;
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
 * Catalogued product types (§7.11) and the prices their rules allow (§7.22), through {@link ProductCatalog}; new types
 * are listed with {@link NewProduct}.
 */
@RestController
@RequestMapping("/api/products")
class ProductController {

    /** The fact a quote gives the price rules, as the widget sale's volume price names it. */
    static final String QUANTITY_ORDERED = "quantityOrdered";

    private final ProductCatalog catalog;
    private final JpaProductCatalog allTypes;
    private final CurrencyRegistry currencies;

    ProductController(ProductCatalog catalog, JpaProductCatalog allTypes, CurrencyRegistry currencies) {
        this.catalog = catalog;
        this.allTypes = allTypes;
        this.currencies = currencies;
    }

    /** Lists a new product type under a catalog entry of the same identifier; a type already listed is a 409. */
    @PostMapping
    ResponseEntity<ProductView> add(@RequestBody NewProduct request) {
        ProductType type = request.toProductType(currencies);
        if (catalog.findProductTypeByProductIdentifier(type.id()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "product type " + type.id().identifier() + " is already listed");
        }
        catalog.addProductType(type);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(type.id().identifier()).toUri();
        return ResponseEntity.created(location).body(ProductView.of(type));
    }

    /** Every type when no filter is given, otherwise types by exactly one of name, category or catalog entry. */
    @GetMapping
    List<ProductView> find(@RequestParam(required = false) String name,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String catalogIdentifier) {
        long filters = Stream.of(name, category, catalogIdentifier).filter(filter -> filter != null).count();
        if (filters == 0) {
            return allTypes.allProductTypes().stream().map(ProductView::of).toList();
        }
        if (filters != 1) {
            throw new IllegalArgumentException("give exactly one of name, category or catalogIdentifier");
        }
        List<ProductType> found;
        if (name != null) {
            found = catalog.findProductTypeByName(Preconditions.requireNonBlank(name, "name"));
        } else if (category != null) {
            found = catalog.findProductTypeByCategory(category);
        } else {
            found = catalog.findProductTypeByCatalogIdentifier(catalogIdentifier);
        }
        return found.stream().map(ProductView::of).toList();
    }

    @GetMapping("/{id}")
    ProductView find(@PathVariable String id) {
        return ProductView.of(type(id));
    }

    /**
     * The prices that apply when ordering {@code quantity} at {@code at} (now if absent), cheapest first: each price's
     * rule set is evaluated against a context holding {@value #QUANTITY_ORDERED}.
     */
    @GetMapping("/{id}/prices")
    List<ProductView.PriceView> prices(@PathVariable String id, @RequestParam int quantity,
            @RequestParam(required = false) String at) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1: " + quantity);
        }
        Instant when = at == null ? Instant.now() : instant(at);
        RuleContext ordering = RuleContext.named("ordering " + quantity)
                .withVariable(QUANTITY_ORDERED, BigDecimal.valueOf(quantity));
        ProductType type = type(id);
        List<Price> prices;
        try {
            prices = type.pricesFor(ordering, when);
        } catch (NoSuchElementException e) {
            // pricesFor throws this only when a precondition needs a fact the context lacks.
            throw new IllegalArgumentException("can't quote: a price rule needs a fact a quote doesn't give ("
                    + e.getMessage() + "); a quote gives only " + QUANTITY_ORDERED, e);
        }
        return prices.stream().map(ProductView.PriceView::of).toList();
    }

    private ProductType type(String id) {
        return catalog.findProductTypeByProductIdentifier(new ProductIdentifier(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no product type " + id));
    }

    private static Instant instant(String at) {
        try {
            return Instant.parse(at);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("at must be an ISO-8601 instant, e.g. 2026-12-04T11:00:00Z: " + at);
        }
    }
}
