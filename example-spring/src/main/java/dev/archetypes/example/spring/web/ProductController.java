package dev.archetypes.example.spring.web;

import dev.archetypes.common.Preconditions;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.web.MoneyView;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.product.JpaProductCatalog;
import dev.archetypes.example.spring.product.ProductMeasures;
import dev.archetypes.example.spring.quantity.JpaUnitConverter;
import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.product.MeasuredProductInstance;
import dev.archetypes.product.MeasuredProductType;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Unit;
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
    private final ProductMeasures measures;
    private final UnitRegistry units;
    private final JpaUnitConverter conversions;

    ProductController(ProductCatalog catalog, JpaProductCatalog allTypes, CurrencyRegistry currencies,
            ProductMeasures measures, UnitRegistry units, JpaUnitConverter conversions) {
        this.catalog = catalog;
        this.allTypes = allTypes;
        this.currencies = currencies;
        this.measures = measures;
        this.units = units;
        this.conversions = conversions;
    }

    private ProductView view(ProductType type) {
        return ProductView.of(type, measures.of(type), units);
    }

    /** Lists a new product type under a catalog entry of the same identifier; a type already listed is a 409. */
    @PostMapping
    ResponseEntity<ProductView> add(@RequestBody NewProduct request) {
        ProductType type = request.toProductType(currencies);
        if (catalog.findProductTypeByProductIdentifier(type.id()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "product type " + type.id().identifier() + " is already listed");
        }
        NewProduct.NewMeasure measure = request.measure();
        Unit preferred = null;
        List<Unit> others = List.of();
        if (measure != null) { // every unit is resolved before anything is listed, so a bad one lists nothing
            preferred = units.unit(Requests.required(measure.preferred(), "measure.preferred"));
            others = measure.possible() == null ? List.of() : measure.possible().stream().map(units::unit).toList();
        }
        catalog.addProductType(type);
        if (preferred != null) {
            measures.save(type, preferred, others);
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(type.id().identifier()).toUri();
        return ResponseEntity.created(location).body(view(type));
    }

    /** Every type when no filter is given, otherwise types by exactly one of name, category or catalog entry. */
    @GetMapping
    List<ProductView> find(@RequestParam(required = false) String name,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String catalogIdentifier) {
        long filters = Stream.of(name, category, catalogIdentifier).filter(filter -> filter != null).count();
        if (filters == 0) {
            return allTypes.allProductTypes().stream().map(this::view).toList();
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
        return found.stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    ProductView find(@PathVariable String id) {
        return view(type(id));
    }

    /**
     * What {@code amount} of {@code unit} costs (Phase 18b, §7.24): the quantity converted to the product's preferred
     * unit along a stored conversion, at the cheapest price that applies at {@code at} (now if absent) to an order of
     * one, as {@link #prices} chooses it. A product type's prices are all in one currency (§7.22), its home currency,
     * so the quote is in that one; a {@code currency} other than it is refused rather than converted.
     */
    @GetMapping("/{id}/measured-quote")
    MeasuredQuoteView measuredQuote(@PathVariable String id, @RequestParam BigDecimal amount,
            @RequestParam String unit, @RequestParam(required = false) String at,
            @RequestParam(required = false) String currency) {
        Requests.decimal(amount, "amount");
        Currency asked = currency == null ? null : Requests.currency(currencies, currency);
        ProductType type = type(id);
        Currency home = type.prices().getFirst().amount().currency();
        if (asked != null && !asked.equals(home)) {
            throw new IllegalArgumentException(id + " is priced in " + home.alphabeticCode() + ", not "
                    + asked.alphabeticCode());
        }
        MeasuredProductType measured = measures.of(type)
                .orElseThrow(() -> new IllegalArgumentException("product type " + id + " isn't sold by measure"));
        Quantity quantity = new Quantity(amount, units.unit(unit));
        MeasuredProductInstance instance = new MeasuredProductInstance(measured,
                new ProductInstance(null, type, List.of(), null), quantity);
        Price price = applying(type, 1, at).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no price of " + id + " applies then"));
        Unit preferredUnit = measured.preferredMetric();
        Quantity inPreferred;
        Money cost;
        try {
            inPreferred = conversions.convert(quantity, preferredUnit);
            cost = quantity.metric().equals(preferredUnit) ? measured.costPerUnit(price).costOf(quantity)
                    : instance.cost(price, conversions.converter());
        } catch (NoSuchElementException none) {
            throw new IllegalArgumentException("no conversion from " + unit + " to " + units.referenceOf(preferredUnit),
                    none);
        }
        return new MeasuredQuoteView(UnitController.QuantityView.of(quantity, units),
                UnitController.QuantityView.of(inPreferred, units), ProductView.PriceView.of(price), MoneyView.of(cost),
                UnitController.text(measured.costPerUnit(price), units));
    }

    /** A measured quote: the quantity asked for, it in the preferred unit, the price used, the cost and the rate. */
    record MeasuredQuoteView(UnitController.QuantityView quantity, UnitController.QuantityView inPreferred,
            ProductView.PriceView price, MoneyView cost, String costPerUnit) {}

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
        return applying(type(id), quantity, at).stream().map(ProductView.PriceView::of).toList();
    }

    /** The prices of {@code type} that apply to an order of {@code quantity} at {@code at} (now if null), cheapest first. */
    private static List<Price> applying(ProductType type, int quantity, String at) {
        Instant when = at == null ? Instant.now() : instant(at);
        RuleContext ordering = RuleContext.named("ordering " + quantity)
                .withVariable(QUANTITY_ORDERED, BigDecimal.valueOf(quantity));
        List<Price> prices;
        try {
            prices = type.pricesFor(ordering, when);
        } catch (NoSuchElementException e) {
            // pricesFor throws this only when a precondition needs a fact the context lacks.
            throw new IllegalArgumentException("can't quote: a price rule needs a fact a quote doesn't give ("
                    + e.getMessage() + "); a quote gives only " + QUANTITY_ORDERED, e);
        }
        return prices;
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
