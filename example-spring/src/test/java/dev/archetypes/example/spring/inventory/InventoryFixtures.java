package dev.archetypes.example.spring.inventory;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** The shared values of the library's inventory tests, with the app's currencies. */
final class InventoryFixtures {

    static final Currency GBP = new CurrencyRegistry().currency("GBP");

    static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    static final Instant T2 = Instant.parse("2026-12-02T09:00:00Z");
    static final Instant T3 = Instant.parse("2026-12-03T09:00:00Z");
    static final Instant T4 = Instant.parse("2026-12-04T09:00:00Z");

    static final ProductType WIDGET = type("widget", "Widget", "2.50");
    static final ProductType WINE = type("wine", "Claret", "12.00");

    static final PartySummary BOB = summary("bob", "Bob Jones");
    static final PartySummary CAROL = summary("carol", "Carol Smith");

    private InventoryFixtures() {}

    static ProductType type(String id, String name, String price) {
        return new ProductType(new ProductIdentifier(id), name, null, null, null,
                List.of(new Price(new Money(new BigDecimal(price), GBP))));
    }

    static PartySummary summary(String id, String name) {
        return new PartySummary(new PartyIdentifier(id), null, name, "1 High Street, London", null, null);
    }

    static ProductInstance instance(ProductType type, String serial) {
        return new ProductInstance(new SerialNumber(serial), type, null, null);
    }

    /** Adds {@code count} instances of {@code type} numbered from {@code first}, all arriving at {@code at}. */
    static List<ProductInstance> stock(Inventory inventory, ProductType type, int first, int count, Instant at) {
        List<ProductInstance> added = new ArrayList<>();
        for (int n = first; n < first + count; n++) {
            ProductInstance instance = instance(type, type.id().identifier() + "-" + n);
            inventory.addProductInstance(instance, at);
            added.add(instance);
        }
        return List.copyOf(added);
    }
}
