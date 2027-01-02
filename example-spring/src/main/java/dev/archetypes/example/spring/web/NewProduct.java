package dev.archetypes.example.spring.web;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.money.Money;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A product type to list (§7.6) with its prices (§7.22). A price may hold only under a rule, written the usual way
 * round, e.g. {@code quantityOrdered >= 10} (§12.16); a quote supplies {@code quantityOrdered}.
 */
record NewProduct(String id, String name, String description, List<NewPrice> prices, NewMeasure measure) {

    /** How a product is sold by measure (§7.24): its preferred unit and the others it may be sold in, by reference. */
    record NewMeasure(String preferred, List<String> possible) {}

    record NewPrice(BigDecimal amount, String currency, Instant validFrom, Instant validTo, NewRule rule) {}

    /** A rule set of one rule, named {@code name}, that holds when {@code condition} does. */
    record NewRule(String name, String condition) {}

    ProductType toProductType(CurrencyRegistry currencies) {
        return new ProductType(new ProductIdentifier(Requests.required(id, "id")), name, description, List.of(),
                List.of(), prices == null ? List.of() : prices.stream().map(p -> price(p, currencies)).toList());
    }

    private static Price price(NewPrice price, CurrencyRegistry currencies) {
        Money amount = new Money(Requests.required(price.amount(), "amount"),
                Requests.currency(currencies, price.currency()));
        NewRule rule = price.rule();
        RuleSet preconditions = rule == null ? null : RuleSet.of(Requests.required(rule.name(), "rule.name"),
                RuleParser.parse(rule.name(), Requests.required(rule.condition(), "rule.condition")));
        return new Price(amount, new ValidityPeriod(price.validFrom(), price.validTo()), preconditions);
    }
}
