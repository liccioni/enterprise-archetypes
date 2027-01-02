package dev.archetypes.example.spring.product;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.product.ArbitraryPrice;
import dev.archetypes.product.Batch;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductFeatureInstance;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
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

    // ---- services ----

    private static ServiceType serviceTypeRoundTrip(ServiceType type) {
        return ProductJson.serviceType(Json.read(Json.write(ProductJson.serviceType(type, CURRENCIES))), CURRENCIES);
    }

    private static ServiceInstance deliveryRoundTrip(ServiceInstance delivery) {
        return ProductJson.serviceInstance(Json.read(Json.write(ProductJson.serviceInstance(delivery, CURRENCIES))),
                delivery.instance(), CURRENCIES);
    }

    @Test
    void roundTripsAServiceTypeWithAPeriodOfOperation() {
        ServiceType type =
                new ServiceType(ProductFixtures.karlanda(), ValidityPeriod.between(WHEN, WHEN.plusSeconds(60)));

        ServiceType back = serviceTypeRoundTrip(type);

        assertSameFields(back, type);
    }

    @Test
    void roundTripsAServiceTypeThatIsAlwaysAvailable() {
        ServiceType always = new ServiceType(ProductFixtures.type("haircut", "Haircut", "20.00"));
        ServiceType fromNow = new ServiceType(always.type(), ValidityPeriod.from(WHEN));

        assertSameFields(serviceTypeRoundTrip(always), always);
        assertThat(serviceTypeRoundTrip(always).periodOfOperation()).isEqualTo(ValidityPeriod.ALWAYS);
        assertSameFields(serviceTypeRoundTrip(fromNow), fromNow);
    }

    @Test
    void roundTripsADeliveryInEveryStatus() {
        ServiceType haircut = new ServiceType(ProductFixtures.type("haircut", "Haircut", "20.00"),
                ValidityPeriod.from(WHEN.minusSeconds(3600)));
        ServiceInstance scheduled = ServiceInstance.schedule(haircut,
                new ProductInstance(new SerialNumber("cut-1"), haircut.type(), null, null), WHEN,
                WHEN.plusSeconds(1800));
        ServiceInstance walkIn = ServiceInstance.schedule(haircut,
                new ProductInstance(new SerialNumber("cut-2"), haircut.type(), null, null), null, null);
        ServiceInstance executing = scheduled.execute(WHEN.plusNanos(5));
        ServiceInstance completed = executing.complete(WHEN.plusSeconds(1700));
        ServiceInstance cancelledEarly = walkIn.cancel(WHEN);
        ServiceInstance cancelledLate = walkIn.execute(WHEN).cancel(WHEN.plusSeconds(60));

        for (ServiceInstance delivery
                : List.of(scheduled, walkIn, executing, completed, cancelledEarly, cancelledLate)) {
            assertSameFields(deliveryRoundTrip(delivery), delivery);
        }
        assertThat(deliveryRoundTrip(completed).status()).isEqualTo(ServiceDeliveryStatus.COMPLETED);
    }

    @Test
    void aDeliveryKeepsItsOwnVersionOfItsServiceTypeButNotItsProductInstance() {
        ServiceType haircut = new ServiceType(ProductFixtures.type("haircut", "Haircut", "20.00"),
                ValidityPeriod.from(WHEN));
        ServiceInstance delivery = ServiceInstance.schedule(haircut,
                new ProductInstance(new SerialNumber("cut-1"), haircut.type(), null, null), WHEN, null);

        var node = ProductJson.serviceInstance(delivery, CURRENCIES);

        assertThat(node.has("instance")).isFalse();
        assertThat(node.get("serviceType").get("validFrom").stringValue()).isEqualTo(WHEN.toString());
    }
}
