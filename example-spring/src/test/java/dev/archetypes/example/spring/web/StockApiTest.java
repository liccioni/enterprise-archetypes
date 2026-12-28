package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Tracking a product's stock and adding to it over HTTP (Phase 16, §8.2–8.5). */
@SpringBootTest
@AutoConfigureMockMvc
class StockApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String product = "GADGET-" + UUID.randomUUID().toString().substring(0, 8);

    private MvcTestResult send(String method, String path, String json) {
        var request = method.equals("PUT") ? mvc.put() : mvc.post();
        return request.uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private MvcTestResult stock() {
        return mvc.get().uri("/api/products/{id}/stock", product).exchange();
    }

    private MvcTestResult track() {
        return send("PUT", "/api/products/" + product + "/inventory", """
                {"restock": {"name": "low", "condition": "cover < reorderLevel"}, "restockContext": {"reorderLevel": 25}}
                """);
    }

    @BeforeEach
    void listTheProduct() {
        assertThat(send("POST", "/api/products", """
                {"id": "%s", "name": "Gadget", "prices": [{"amount": "1.00", "currency": "GBP"}]}
                """.formatted(product))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anUntrackedProductHasNoStock() {
        assertThat(stock()).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.tracked", v -> v.assertThat().isEqualTo(false))
                .hasPathSatisfying("$.available", v -> v.assertThat().isEqualTo(0))
                .hasPathSatisfying("$.instances", v -> v.assertThat().asList().isEmpty());
    }

    @Test
    void trackingAProductShowsItsReorderLevelAndRefusesASecondTime() {
        assertThat(track()).hasStatus(HttpStatus.CREATED).bodyJson()
                .hasPathSatisfying("$.tracked", v -> v.assertThat().isEqualTo(true))
                .hasPathSatisfying("$.reorderLevel", v -> v.assertThat().isEqualTo(25));
        assertThat(track()).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void addingStockNumbersTheInstancesAndTheRestockRuleWeighsTheCover() {
        track();
        assertThat(send("POST", "/api/products/" + product + "/stock", """
                {"count": 20}""")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.available", v -> v.assertThat().isEqualTo(20))
                .hasPathSatisfying("$.instances.length()", v -> v.assertThat().isEqualTo(20))
                .hasPathSatisfying("$.instances[0].serial", v -> v.assertThat().isEqualTo(product + "-0001"))
                .hasPathSatisfying("$.instances[0].status", v -> v.assertThat().isEqualTo("AVAILABLE"))
                .hasPathSatisfying("$.needsRestock", v -> v.assertThat().isEqualTo(true));
        assertThat(send("POST", "/api/products/" + product + "/stock", """
                {"count": 10}""")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.available", v -> v.assertThat().isEqualTo(30))
                .hasPathSatisfying("$.instances[29].serial", v -> v.assertThat().isEqualTo(product + "-0030"))
                .hasPathSatisfying("$.needsRestock", v -> v.assertThat().isEqualTo(false));
    }

    @Test
    void stockCanOnlyBeAddedToATrackedProductInASensibleCount() {
        assertThat(send("POST", "/api/products/" + product + "/stock", """
                {"count": 5}""")).hasStatus(HttpStatus.NOT_FOUND);
        track();
        assertThat(send("POST", "/api/products/" + product + "/stock", """
                {"count": 0}""")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("POST", "/api/products/" + product + "/stock", """
                {"count": 1001}""")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anUnknownProductIsNotFound() {
        assertThat(mvc.get().uri("/api/products/NOPE-{x}/stock", product).exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("PUT", "/api/products/NOPE-" + product + "/inventory", "{}"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aProductTrackedWithoutARestockRuleNeverNeedsRestocking() {
        assertThat(send("PUT", "/api/products/" + product + "/inventory", "{}")).hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.needsRestock", v -> v.assertThat().isEqualTo(false))
                .hasPathSatisfying("$.reorderLevel", v -> v.assertThat().isNull());
    }

    @Test
    void aRestockRuleNeedsNoContextOfItsOwn() {
        assertThat(send("PUT", "/api/products/" + product + "/inventory", """
                {"restock": {"name": "empty", "condition": "cover < 1"}}""")).hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.needsRestock", v -> v.assertThat().isEqualTo(true))
                .hasPathSatisfying("$.reorderLevel", v -> v.assertThat().isNull());
    }
}
