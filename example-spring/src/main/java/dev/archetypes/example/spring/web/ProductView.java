package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.example.spring.rule.RuleSetJson;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductType;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** A product type in a response (§7.6), with every price it has. */
public record ProductView(String id, String name, String description, List<PriceView> prices) {

    static ProductView of(ProductType type) {
        return new ProductView(type.id().identifier(), type.name(), type.description(),
                type.prices().stream().map(PriceView::of).toList());
    }

    /**
     * A price (§7.22): what it costs, when it applies and, if only some may have it, the rule set that decides; that
     * is written as {@link RuleSetJson} writes it for the database.
     */
    public record PriceView(MoneyView amount, Instant validFrom, Instant validTo, JsonNode preconditions) {

        static PriceView of(Price price) {
            return new PriceView(MoneyView.of(price.amount()), price.validity().validFrom(),
                    price.validity().validTo(),
                    price.preconditions() == null ? null : Json.read(RuleSetJson.toJson(price.preconditions())));
        }
    }
}
