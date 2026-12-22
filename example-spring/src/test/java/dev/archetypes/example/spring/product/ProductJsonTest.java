package dev.archetypes.example.spring.product;

import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.example.spring.party.AppAuthentication.PasswordCheck;
import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.product.ArbitraryPrice;
import dev.archetypes.product.Batch;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductFeatureInstance;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductJsonTest {

    private static final CurrencyRegistry CURRENCIES = new CurrencyRegistry();
    private static final Instant WHEN = Instant.parse("2026-07-01T12:00:00.123456789Z");

    private static ProductType typeRoundTrip(ProductType type) {
        return ProductJson.productType(Json.read(Json.write(ProductJson.productType(type, CURRENCIES))), CURRENCIES);
    }

    private static ProductInstance instanceRoundTrip(ProductInstance instance) {
        return ProductJson.productInstance(
                Json.read(Json.write(ProductJson.productInstance(instance, CURRENCIES))), CURRENCIES);
    }

    @Test
    void roundTripsAProductTypeWithEveryField() {
        ProductType type = ProductFixtures.karlanda();

        ProductType back = typeRoundTrip(type);

        assertThat(back).isEqualTo(type);
        assertSameFields(back, type);
    }

    @Test
    void roundTripsASparseProductType() {
        ProductType type = ProductFixtures.type("widget", "Widget", "2.50");

        assertSameFields(typeRoundTrip(type), type);
    }

    @Test
    void roundTripsAnInstanceWithFeaturesAnOfferedPriceAndABatch() {
        ProductType sofa = ProductFixtures.karlanda();
        PartySignature checker =
                new PartySignature(new PartyIdentifier("qa"), WHEN, "checked", new PasswordCheck("qa"));
        Batch batch = new Batch(new BatchIdentifier("B-2026.07"), sofa.id(), 20, WHEN, WHEN.plusSeconds(1),
                WHEN.plusSeconds(2), WHEN.plusSeconds(3), new SerialNumber("S-1"), new SerialNumber("S-20"),
                "first run", List.of(checker));
        ProductInstance instance = new ProductInstance(new SerialNumber("S-7"), sofa,
                List.of(new ProductFeatureInstance(ProductFixtures.UPHOLSTERY, "blue"),
                        new ProductFeatureInstance(ProductFixtures.LEGS, "birch")),
                sofa.prices().get(1), batch);

        ProductInstance back = instanceRoundTrip(instance);

        assertSameFields(back, instance);
    }

    @Test
    void roundTripsAnInstanceSoldAtAnArbitraryPrice() {
        ProductType widget = ProductFixtures.type("widget", "Widget", "2.50");
        PartySignature manager = new PartySignature(new PartyIdentifier("manager"), WHEN, null, null);
        ProductInstance instance = new ProductInstance(new SerialNumber("W-1"), widget, null,
                new ArbitraryPrice(ProductFixtures.gbp("1.99"), "shop-soiled", List.of(manager)));

        assertSameFields(instanceRoundTrip(instance), instance);
    }

    @Test
    void roundTripsASparseInstance() {
        ProductType widget = ProductFixtures.type("widget", "Widget", "2.50");
        ProductInstance numbered = new ProductInstance(new SerialNumber("W-2"), widget, null, null);
        ProductInstance unnumbered = new ProductInstance(null, widget, null, null);
        Batch sparseBatch = new Batch(new BatchIdentifier("B-1"), widget.id(), 1, null, null, null, null, null, null,
                null, null);
        ProductInstance batched = new ProductInstance(new SerialNumber("W-3"), widget, null, null, sparseBatch);

        assertSameFields(instanceRoundTrip(numbered), numbered);
        assertSameFields(instanceRoundTrip(unnumbered), unnumbered);
        assertSameFields(instanceRoundTrip(batched), batched);
    }

    @Test
    void readsAnInstanceWhoseOptionalFieldsAreAbsent() {
        ProductType widget = ProductFixtures.type("widget", "Widget", "2.50");
        ProductInstance instance = new ProductInstance(new SerialNumber("W-4"), widget, null, null);
        var node = ProductJson.productInstance(instance, CURRENCIES);
        node.remove("salePrice");
        node.remove("batch");
        ((tools.jackson.databind.node.ObjectNode) node.get("type").get("prices").get(0)).remove("preconditions");

        assertSameFields(ProductJson.productInstance(node, CURRENCIES), instance);
    }

    @Test
    void refusesAnUnknownSalePriceType() {
        ProductType widget = ProductFixtures.type("widget", "Widget", "2.50");
        var node = ProductJson.productInstance(new ProductInstance(new SerialNumber("W-1"), widget, null,
                widget.prices().getFirst()), CURRENCIES);
        ((tools.jackson.databind.node.ObjectNode) node.get("salePrice")).put("type", "Barter");

        assertThatThrownBy(() -> ProductJson.productInstance(node, CURRENCIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Barter");
    }
}
