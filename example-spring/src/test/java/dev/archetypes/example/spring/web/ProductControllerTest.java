package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

    private static final Instant ORDERED = Instant.parse("2026-12-04T11:00:00Z");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ProductCatalog catalog;

    @Autowired
    CurrencyRegistry currencies;

    private Money gbp(String amount) {
        return new Money(new BigDecimal(amount), currencies.currency("GBP"));
    }

    /** A widget with a list price and a volume price for ten or more, valid from 2026, under a unique name. */
    private ProductType widget(String catalogIdentifier, String category) {
        RuleSet tenOrMore = RuleSet.of("volume discount", Rule.builder("tenOrMore")
                .variable("quantityOrdered").number(10)
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());
        ProductType widget = new ProductType(ProductIdentifier.random(), "Widget " + UUID.randomUUID(),
                "a standard widget", List.of(), List.of(), List.of(
                        new Price(gbp("2.5")),
                        new Price(gbp("2.25"), ValidityPeriod.from(Instant.parse("2026-01-01T00:00:00Z")),
                                tenOrMore)));
        catalog.addEntry(catalogIdentifier, "widgets", Set.of(category), widget);
        return widget;
    }

    private ProductType widget() {
        return widget("CAT-" + UUID.randomUUID(), "category " + UUID.randomUUID());
    }

    /** Amounts come back as the DECIMAL column holds them: equal, trailing zeros stripped (see {@code Amounts}). */
    @Test
    void showsATypeWithItsPricesAndTheirRules() {
        ProductType widget = widget();

        assertThat(mvc.get().uri("/api/products/{id}", widget.id().identifier())).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("""
                        {"id": "%s", "name": "%s", "description": "a standard widget", "prices": [
                          {"amount": {"amount": "2.5", "currency": "GBP"}, "validFrom": null, "validTo": null,
                           "preconditions": null},
                          {"amount": {"amount": "2.25", "currency": "GBP"}, "validFrom": "2026-01-01T00:00:00Z",
                           "validTo": null, "preconditions": {"name": "volume discount"}}]}
                        """.formatted(widget.id().identifier(), widget.name()));
    }

    @Test
    void anUnknownTypeIsNotFound() {
        assertThat(mvc.get().uri("/api/products/{id}", "NO-SUCH-TYPE")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/products/{id}/prices", "NO-SUCH-TYPE").param("quantity", "1"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aMalformedIdentifierIsABadRequest() {
        assertThat(mvc.get().uri("/api/products/{id}", "not an id!")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void findsTypesByNameCategoryOrCatalogEntry() {
        String entry = "CAT-" + UUID.randomUUID();
        String category = "category " + UUID.randomUUID();
        ProductType widget = widget(entry, category);
        List<String> ids = List.of(widget.id().identifier());

        assertThat(mvc.get().uri("/api/products").param("name", widget.name())).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").isEqualTo(ids);
        assertThat(mvc.get().uri("/api/products").param("category", category)).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").isEqualTo(ids);
        assertThat(mvc.get().uri("/api/products").param("catalogIdentifier", entry)).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").isEqualTo(ids);
    }

    @Test
    void searchingNeedsExactlyOneFilter() {
        assertThat(mvc.get().uri("/api/products")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products").param("name", "Widget").param("category", "widgets"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products").param("name", " ")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void quotesThePricesWhoseRulesHold() {
        ProductType widget = widget();
        String id = widget.id().identifier();

        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "12")
                .param("at", ORDERED.toString())).hasStatusOk().bodyJson()
                .extractingPath("$[*].amount.amount").isEqualTo(List.of("2.25", "2.5"));
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "1")
                .param("at", ORDERED.toString())).hasStatusOk().bodyJson()
                .extractingPath("$[*].amount.amount").isEqualTo(List.of("2.5"));
        // Before the volume price's validity, only the list price applies whatever the quantity.
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "12")
                .param("at", "2025-06-01T00:00:00Z")).hasStatusOk().bodyJson()
                .extractingPath("$[*].amount.amount").isEqualTo(List.of("2.5"));
        // Without "at", prices are quoted for now.
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "12")).hasStatusOk()
                .bodyJson().extractingPath("$[*].amount.amount").isEqualTo(List.of("2.25", "2.5"));
    }

    @Test
    void badQuotesAreBadRequests() {
        String id = widget().id().identifier();

        assertThat(mvc.get().uri("/api/products/{id}/prices", id)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "0"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "twelve"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products/{id}/prices", id).param("quantity", "12").param("at", "tomorrow"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                .contains("ISO-8601");
    }

    @Test
    void aPriceRuleNeedingAFactTheQuoteLacksIsABadRequest() {
        RuleSet loyal = RuleSet.of("loyal customers", Rule.builder("fiveYears")
                .variable("yearsAsCustomer").number(5)
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());
        ProductType type = new ProductType(ProductIdentifier.random(), "Loyalty widget", null, List.of(), List.of(),
                List.of(new Price(gbp("2.00"), ValidityPeriod.ALWAYS, loyal)));
        catalog.addProductType(type);

        assertThat(mvc.get().uri("/api/products/{id}/prices", type.id().identifier()).param("quantity", "1"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                .startsWith("can't quote: a price rule needs a fact a quote doesn't give");
    }
}
