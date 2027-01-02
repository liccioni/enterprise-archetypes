package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.example.persistence.web.MoneyView;
import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.product.MeasuredProductType;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductType;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/** A product type in a response (§7.6), with every price it has. */
public record ProductView(String id, String name, String description, List<PriceView> prices, MeasureView measure) {

    static ProductView of(ProductType type) {
        return new ProductView(type.id().identifier(), type.name(), type.description(),
                type.prices().stream().map(PriceView::of).toList(), null);
    }

    /** {@code type}, and how it is measured if {@code measured} is present (Phase 18b). */
    static ProductView of(ProductType type, Optional<MeasuredProductType> measured, UnitRegistry units) {
        if (measured.isEmpty()) {
            return of(type);
        }
        MeasuredProductType measure = measured.get();
        return new ProductView(type.id().identifier(), type.name(), type.description(),
                type.prices().stream().map(price -> PriceView.of(price,
                        UnitController.text(measure.costPerUnit(price), units))).toList(),
                MeasureView.of(measure, units));
    }

    /** The units a product is sold by (§7.24): its preferred unit, and the others in reference order. */
    public record MeasureView(UnitController.UnitView preferred, List<UnitController.UnitView> possible) {

        static MeasureView of(MeasuredProductType measure, UnitRegistry units) {
            return new MeasureView(UnitController.UnitView.of(measure.preferredMetric(), units),
                    measure.possibleMetrics().stream().filter(unit -> !unit.equals(measure.preferredMetric()))
                            .map(unit -> UnitController.UnitView.of(unit, units))
                            .sorted(Comparator.comparing(UnitController.UnitView::symbol)).toList());
        }
    }

    /**
     * A price (§7.22): what it costs, when it applies and, if only some may have it, the rule set that decides; that
     * is written as {@link RuleSetJson} writes it for the database.
     */
    public record PriceView(
            MoneyView amount, Instant validFrom, Instant validTo, JsonNode preconditions, String perUnit) {

        static PriceView of(Price price) {
            return of(price, null);
        }

        /** {@code price}, with {@code perUnit} saying what one preferred unit costs at it, for a measured product. */
        static PriceView of(Price price, String perUnit) {
            return new PriceView(MoneyView.of(price.amount()), price.validity().validFrom(),
                    price.validity().validTo(),
                    price.preconditions() == null ? null : Json.read(RuleSetJson.toJson(price.preconditions())),
                    perUnit);
        }
    }
}
