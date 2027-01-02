package dev.archetypes.example.spring.product;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.support.LibraryJson;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.product.ArbitraryPrice;
import dev.archetypes.product.Batch;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductFeatureInstance;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SalePrice;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import java.util.LinkedHashSet;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Product types and product instances as JSON and back, written by hand, for the archetypes that keep a snapshot of a
 * type rather than a reference to the catalog's current one (an instance keeps the version of its type it was made
 * with), and service types and deliveries of services. A sale price is tagged {@code "Price"} or {@code "ArbitraryPrice"}; a feature value is stored by its feature's
 * name and read back against the instance's type.
 */
public final class ProductJson {

    private ProductJson() {}

    /**
     * {@code type} as JSON.
     *
     * @throws java.util.NoSuchElementException if a price is in a currency {@code currencies} doesn't know
     */
    public static ObjectNode productType(ProductType type, CurrencyRegistry currencies) {
        Objects.requireNonNull(type, "type");
        ObjectNode node = Json.object();
        node.put("id", type.id().identifier());
        node.put("name", type.name());
        node.put("description", type.description());
        node.set("mandatoryFeatures", Json.array(type.mandatoryFeatures(), ProductJson::feature));
        node.set("optionalFeatures", Json.array(type.optionalFeatures(), ProductJson::feature));
        node.set("prices", Json.array(type.prices(), price -> price(price, currencies)));
        return node;
    }

    public static ProductType productType(JsonNode node, CurrencyRegistry currencies) {
        return new ProductType(new ProductIdentifier(Json.requiredString(node, "id")),
                Json.requiredString(node, "name"), Json.string(node, "description"),
                Json.list(node.get("mandatoryFeatures"), ProductJson::feature),
                Json.list(node.get("optionalFeatures"), ProductJson::feature),
                Json.list(node.get("prices"), price -> price(price, currencies)));
    }

    /**
     * {@code instance} as JSON, with the whole of its type.
     *
     * @throws IllegalArgumentException if its sale price or batch carries a signature whose authentication isn't
     *     the app's own ({@link LibraryJson#signature})
     */
    public static ObjectNode productInstance(ProductInstance instance, CurrencyRegistry currencies) {
        Objects.requireNonNull(instance, "instance");
        ObjectNode node = Json.object();
        node.put("serialNumber", instance.serialNumber() == null ? null : instance.serialNumber().identifier());
        node.set("type", productType(instance.type(), currencies));
        node.set("features", Json.array(instance.features(), feature -> Json.object()
                .put("name", feature.name())
                .put("value", feature.value())));
        node.set("salePrice", instance.salePrice() == null ? null : salePrice(instance.salePrice(), currencies));
        node.set("batch", instance.batch() == null ? null : batch(instance.batch()));
        return node;
    }

    public static ProductInstance productInstance(JsonNode node, CurrencyRegistry currencies) {
        ProductType type = productType(node.required("type"), currencies);
        String serial = Json.string(node, "serialNumber");
        JsonNode salePrice = node.get("salePrice");
        JsonNode batch = node.get("batch");
        return new ProductInstance(serial == null ? null : new SerialNumber(serial), type,
                Json.list(node.get("features"), feature -> new ProductFeatureInstance(
                        type.featureType(Json.requiredString(feature, "name")).orElseThrow(),
                        Json.requiredString(feature, "value"))),
                isNull(salePrice) ? null : salePrice(salePrice, currencies),
                isNull(batch) ? null : batch(batch));
    }

    /**
     * {@code type} as JSON: the whole of its product type and its period of operation.
     *
     * @throws java.util.NoSuchElementException if a price is in a currency {@code currencies} doesn't know
     */
    public static ObjectNode serviceType(ServiceType type, CurrencyRegistry currencies) {
        Objects.requireNonNull(type, "type");
        ObjectNode node = Json.object();
        node.set("type", productType(type.type(), currencies));
        Json.putInstant(node, "validFrom", type.periodOfOperation().validFrom());
        Json.putInstant(node, "validTo", type.periodOfOperation().validTo());
        return node;
    }

    public static ServiceType serviceType(JsonNode node, CurrencyRegistry currencies) {
        return new ServiceType(productType(node.required("type"), currencies),
                new ValidityPeriod(Json.instant(node, "validFrom"), Json.instant(node, "validTo")));
    }

    /**
     * {@code delivery} as JSON without its product instance, which is stored on its own: the whole of its service
     * type, its status, and its scheduled and actual times.
     *
     * @throws java.util.NoSuchElementException if a price is in a currency {@code currencies} doesn't know
     */
    public static ObjectNode serviceInstance(ServiceInstance delivery, CurrencyRegistry currencies) {
        Objects.requireNonNull(delivery, "delivery");
        ObjectNode node = Json.object();
        node.set("serviceType", serviceType(delivery.serviceType(), currencies));
        node.put("status", delivery.status().name());
        Json.putInstant(node, "scheduledStart", delivery.scheduledStart());
        Json.putInstant(node, "scheduledEnd", delivery.scheduledEnd());
        Json.putInstant(node, "start", delivery.start());
        Json.putInstant(node, "end", delivery.end());
        return node;
    }

    /** The delivery {@code node} describes, of {@code instance}, the product instance stored beside it. */
    public static ServiceInstance serviceInstance(JsonNode node, ProductInstance instance, CurrencyRegistry currencies) {
        return new ServiceInstance(serviceType(node.required("serviceType"), currencies), instance,
                ServiceDeliveryStatus.valueOf(Json.requiredString(node, "status")),
                Json.instant(node, "scheduledStart"), Json.instant(node, "scheduledEnd"),
                Json.instant(node, "start"), Json.instant(node, "end"));
    }

    private static ObjectNode feature(ProductFeatureType feature) {
        ObjectNode node = Json.object();
        node.put("name", feature.name());
        node.put("description", feature.description());
        node.set("possibleValues", Json.strings(feature.possibleValues().stream().sorted().toList()));
        return node;
    }

    private static ProductFeatureType feature(JsonNode node) {
        return new ProductFeatureType(Json.requiredString(node, "name"), Json.string(node, "description"),
                new LinkedHashSet<>(Json.strings(node.get("possibleValues"))));
    }

    private static ObjectNode price(Price price, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        node.set("amount", LibraryJson.money(price.amount(), currencies));
        Json.putInstant(node, "validFrom", price.validity().validFrom());
        Json.putInstant(node, "validTo", price.validity().validTo());
        node.set("preconditions", price.preconditions() == null ? null : RuleSetJson.node(price.preconditions()));
        return node;
    }

    private static Price price(JsonNode node, CurrencyRegistry currencies) {
        JsonNode preconditions = node.get("preconditions");
        return new Price(LibraryJson.money(node.required("amount"), currencies),
                new ValidityPeriod(Json.instant(node, "validFrom"), Json.instant(node, "validTo")),
                isNull(preconditions) ? null : RuleSetJson.ruleSet(preconditions));
    }

    private static ObjectNode salePrice(SalePrice salePrice, CurrencyRegistry currencies) {
        return switch (salePrice) {
            case Price price -> price(price, currencies).put("type", "Price");
            case ArbitraryPrice arbitrary -> {
                ObjectNode node = Json.object();
                node.put("type", "ArbitraryPrice");
                node.set("amount", LibraryJson.money(arbitrary.amount(), currencies));
                node.put("reason", arbitrary.reason());
                node.set("approvedBy", Json.array(arbitrary.approvedBy(), LibraryJson::signature));
                yield node;
            }
        };
    }

    private static SalePrice salePrice(JsonNode node, CurrencyRegistry currencies) {
        String type = Json.requiredString(node, "type");
        return switch (type) {
            case "Price" -> price(node, currencies);
            case "ArbitraryPrice" -> new ArbitraryPrice(LibraryJson.money(node.required("amount"), currencies),
                    Json.string(node, "reason"), Json.list(node.get("approvedBy"), LibraryJson::signature));
            default -> throw new IllegalArgumentException("unknown sale price type " + type);
        };
    }

    private static ObjectNode batch(Batch batch) {
        ObjectNode node = Json.object();
        node.put("batchIdentifier", batch.batchIdentifier().identifier());
        node.put("batchOf", batch.batchOf().identifier());
        node.put("numberInBatch", batch.numberInBatch());
        Json.putInstant(node, "dateProduced", batch.dateProduced());
        Json.putInstant(node, "sellBy", batch.sellBy());
        Json.putInstant(node, "useBy", batch.useBy());
        Json.putInstant(node, "bestBefore", batch.bestBefore());
        node.put("startSerialNumber", serial(batch.startSerialNumber()));
        node.put("endSerialNumber", serial(batch.endSerialNumber()));
        node.put("comments", batch.comments());
        node.set("checkedBy", Json.array(batch.checkedBy(), LibraryJson::signature));
        return node;
    }

    private static Batch batch(JsonNode node) {
        return new Batch(new BatchIdentifier(Json.requiredString(node, "batchIdentifier")),
                new ProductIdentifier(Json.requiredString(node, "batchOf")), Json.integer(node, "numberInBatch"),
                Json.instant(node, "dateProduced"), Json.instant(node, "sellBy"), Json.instant(node, "useBy"),
                Json.instant(node, "bestBefore"), serial(node, "startSerialNumber"), serial(node, "endSerialNumber"),
                Json.string(node, "comments"), Json.list(node.get("checkedBy"), LibraryJson::signature));
    }

    private static String serial(SerialNumber serial) {
        return serial == null ? null : serial.identifier();
    }

    private static SerialNumber serial(JsonNode node, String field) {
        String serial = Json.string(node, field);
        return serial == null ? null : new SerialNumber(serial);
    }

    private static boolean isNull(JsonNode node) {
        return node == null || node.isNull();
    }
}
