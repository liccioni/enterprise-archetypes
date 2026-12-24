package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The list endpoints the back office's tables read: parties with their roles, products and orders (Phase 14). */
@SpringBootTest
@AutoConfigureMockMvc
class ListApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String acme = "acme-" + suffix;
    private final String bob = "bob-" + suffix;
    private final String widget = "WIDGET-" + suffix;
    private final String acmeName = "Acme Ltd " + suffix;
    private final String employee = "Employee-" + suffix;

    private MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @BeforeEach
    void theWidgetSale() {
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "ORGANIZATION", "name": "%s",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["1 Factory Lane"], "country": "GB", "uses": ["office"]},
                               {"kind": "EMAIL", "emailAddress": "hello@acme.example", "uses": ["sales"]}]}
                """.formatted(acme, acmeName))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "PERSON", "givenName": "Bob", "familyName": "Jones %s",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "country": "GB", "uses": ["home"]}]}
                """.formatted(bob, suffix))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/products", """
                {"id": "%s", "name": "Widget", "prices": [{"amount": "2.50", "currency": "GBP"}]}
                """.formatted(widget))).hasStatus(HttpStatus.CREATED);
    }

    private String order(String purchaser, int quantity) throws Exception {
        MvcTestResult result = post("/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%1$s", "ORDER_INITIATOR": "%s",
                             "PURCHASER": "%2$s"}, "orderReceiver": "%2$s",
                 "lines": [{"productType": "%s", "quantity": %d, "taxes": [{"type": "VAT", "rate": "17.5"}]}]}
                """.formatted(acme, purchaser, widget, quantity));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void bobIsAnEmployee() {
        assertThat(post("/api/role-types", """
                {"name": "%s", "description": "works for an employer", "playedBy": ["PERSON"]}
                """.formatted(employee))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties/" + bob + "/roles", "{\"type\": \"%s\"}".formatted(employee)))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void allPartiesWithTheirRoles() {
        bobIsAnEmployee();

        MvcTestResult result = mvc.get().uri("/api/parties").exchange();

        assertThat(result).hasStatusOk().bodyJson().satisfies(json -> {
            List<String> names = JsonPath.read(result.getResponse().getContentAsString(), "$[*].name");
            assertThat(names).contains(acmeName, "Bob Jones " + suffix)
                    .isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
            assertThat(json).extractingPath("$[?(@.id == '%s')].roles".formatted(bob))
                    .isEqualTo(List.of(List.of(employee)));
        });
    }

    @Test
    void aPartyShowsItsAddresses() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName)).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$[0].addresses[1].kind").isEqualTo("EMAIL");
                    assertThat(json).extractingPath("$[0].addresses[1].text").isEqualTo("hello@acme.example");
                });
    }

    @Test
    void partiesMatchingText() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName.toUpperCase())).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.length()").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].name").isEqualTo(acmeName);
                });
        assertThat(mvc.get().uri("/api/parties").param("q", "ACME LTD " + suffix.substring(0, 4))).hasStatusOk()
                .bodyJson().extractingPath("$[0].id").isEqualTo(acme);
    }

    @Test
    void textWithANameIsABadRequest() {
        assertThat(mvc.get().uri("/api/parties").param("q", "a").param("name", "Acme Ltd"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.get().uri("/api/parties").param("q", "a").param("registeredIdentifier", "1"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aPartyWithNoRolesHasAnEmptyList() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName)).hasStatusOk()
                .bodyJson().extractingPath("$[0].roles").isEqualTo(List.of());
    }

    @Test
    void allProducts() {
        assertThat(mvc.get().uri("/api/products")).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").asArray().contains(widget);
    }

    @Test
    void twoProductFiltersAreStillABadRequest() {
        assertThat(mvc.get().uri("/api/products").param("name", "Widget").param("category", "x"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/products").param("name", "Widget")).hasStatusOk();
    }

    @Test
    void ordersNewestFirstWithPurchaserAndTotal() throws Exception {
        String earlier = order(acme, 1);
        String later = order(bob, 12);

        assertThat(mvc.get().uri("/api/orders")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[0].id").isEqualTo(later);
            assertThat(json).extractingPath("$[1].id").isEqualTo(earlier);
            assertThat(json).extractingPath("$[0].purchaser.id").isEqualTo(bob);
            assertThat(json).extractingPath("$[1].purchaser.name").isEqualTo(acmeName);
            assertThat(json).extractingPath("$[0].total.currency").isEqualTo("GBP");
            assertThat(json).extractingPath("$[0].status").isEqualTo("INITIALIZING");
        });
    }

    @Test
    void ordersOfOneParty() throws Exception {
        order(acme, 1);
        String bobs = order(bob, 2);

        assertThat(mvc.get().uri("/api/orders").param("partyId", bob)).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").isEqualTo(List.of(bobs));
        assertThat(mvc.get().uri("/api/orders").param("partyId", "nobody-" + suffix)).hasStatusOk()
                .bodyJson().extractingPath("$.length()").isEqualTo(0);
    }

    @Test
    void anUnpricedOrderHasNoTotal() {
        assertThat(post("/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PURCHASER": "%s"}, "lines": []}
                """.formatted(acme, bob))).hasStatus(HttpStatus.CREATED);

        assertThat(mvc.get().uri("/api/orders").param("partyId", bob)).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$[0].total").isNull();
                    assertThat(json).extractingPath("$[0].purchaser.id").isEqualTo(bob);
                });
    }
}
