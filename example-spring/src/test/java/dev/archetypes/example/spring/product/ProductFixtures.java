package dev.archetypes.example.spring.product;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

final class ProductFixtures {

    static final Currency GBP = new CurrencyRegistry().currency("GBP");

    static final ProductFeatureType UPHOLSTERY =
            new ProductFeatureType("upholstery colour", null, Set.of("sand", "black", "blue", "red"));
    static final ProductFeatureType LEGS = new ProductFeatureType("legs", "leg material", Set.of("birch", "aluminum"));
    static final ProductFeatureType CUSHIONS = new ProductFeatureType("cushions", "extra cushions", Set.of("2", "4"));

    static final RuleSet VOLUME = RuleSet.of("volume discount", Rule.builder("tenOrMore")
            .variable("quantityOrdered").variable("volumeThreshold")
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());

    private ProductFixtures() {}

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    /** The Karlanda sofa: features of both kinds, a list price and a volume price with preconditions and a validity. */
    static ProductType karlanda() {
        Price list = new Price(gbp("499.00"));
        Price volume = new Price(gbp("449.50"), ValidityPeriod.between(
                Instant.parse("2026-01-01T00:00:00.000000001Z"), Instant.parse("2027-01-01T00:00:00Z")), VOLUME);
        return new ProductType(new ProductIdentifier("SOFA-KARLANDA"), "Karlanda", "a three-seat sofa",
                List.of(UPHOLSTERY), List.of(LEGS, CUSHIONS), List.of(list, volume));
    }

    static ProductType type(String id, String name, String price) {
        return new ProductType(new ProductIdentifier(id), name, null, List.of(), List.of(),
                List.of(new Price(gbp(price))));
    }
}
