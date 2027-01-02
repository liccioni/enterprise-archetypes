package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.inventory.CapacityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/**
 * A slot that comes on sale with no event (a capacity manager releasing it as time passes) serves the waiting list as
 * soon as anyone looks at the order, the product's stock or its slots: no timer runs in the background (#95, #138).
 */
@SpringBootTest(properties = "spring.application.name=waiting-on-demand-test")
@AutoConfigureMockMvc
class WaitingListOnDemandApiTest {

    /** Releases slots only once the test opens the gate, as time passing would. */
    static final AtomicBoolean GATE = new AtomicBoolean();

    /** Makes the {@code broken} capacity manager throw once the test sets it. */
    static final AtomicBoolean BREAK = new AtomicBoolean();

    @TestConfiguration
    static class Managers {

        @Bean
        CapacityManager gate() {
            return (slot, at) -> GATE.get();
        }

        @Bean
        CapacityManager broken() {
            return (slot, at) -> {
                if (BREAK.get()) {
                    throw new IllegalStateException("capacity manager down");
                }
                return GATE.get();
            };
        }
    }

    @Autowired
    MockMvcTester mvc;

    final String suffix = UUID.randomUUID().toString().substring(0, 8);
    final String service = "GATE-" + suffix;
    final String acme = "acme-" + suffix;
    final String bob = "bob-" + suffix;

    MvcTestResult send(String method, String path, String json) {
        var request = method.equals("PUT") ? mvc.put().uri(path) : mvc.post().uri(path);
        return request.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    JsonNode ok(MvcTestResult result, int status) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(status);
        return UnitApiTest.status(result, status);
    }

    @BeforeEach
    void aGatedServiceAndParties() throws Exception {
        GATE.set(false);
        BREAK.set(false);
        ok(send("POST", "/api/products", """
                {"id": "%s", "name": "Gated fitting", "prices": [{"amount": "50.00", "currency": "GBP"}]}"""
                .formatted(service)), 201);
        ok(send("PUT", "/api/products/" + service + "/service-inventory", "{\"capacityManager\": \"gate\"}"), 201);
        Instant start = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(1));
        ok(send("POST", "/api/products/" + service + "/slots",
                "{\"start\": \"%s\", \"minutes\": 60, \"count\": 1}".formatted(start)), 200);
        for (String[] party : new String[][] {{acme, "ORGANIZATION", "\"name\": \"Acme " + suffix + "\""},
                {bob, "PERSON", "\"givenName\": \"Bob\", \"familyName\": \"Jones " + suffix + "\""}}) {
            ok(send("POST", "/api/parties", """
                    {"id": "%s", "kind": "%s", %s, "addresses": [{"kind": "GEOGRAPHIC", "lines": ["1 Mill Road"],
                     "city": "Leeds", "country": "GB", "uses": ["work"]}]}""".formatted(party[0], party[1], party[2])),
                    201);
        }
    }

    @ParameterizedTest(name = "looking at the {0} serves the waiting list")
    @ValueSource(strings = {"order", "stock", "slots"})
    void lookingServesTheWaitingList(String what) throws Exception {
        String order = ok(send("POST", "/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s",
                 "PURCHASER": "%s"}, "orderReceiver": "%s", "lines": [{"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}]}""".formatted(acme, acme, bob, bob, bob, service)), 201)
                .get("id").stringValue();
        JsonNode opened = ok(send("POST", "/api/orders/" + order + "/events", "{\"type\": \"OPEN\"}"), 200);
        assertThat(opened.get("stock").get(0).get("state").stringValue()).isEqualTo("WAITING");
        GATE.set(true); // the slot comes on sale; nothing happens until someone looks
        String path = switch (what) {
            case "order" -> "/api/orders/" + order;
            case "stock" -> "/api/products/" + service + "/stock";
            default -> "/api/products/" + service + "/slots";
        };
        ok(mvc.get().uri(path).exchange(), 200);
        JsonNode stock = ok(mvc.get().uri("/api/orders/" + order).exchange(), 200).get("stock").get(0);
        assertThat(stock.get("state").stringValue()).isEqualTo("RESERVED");
    }

    @Test
    void oneProductsBrokenCapacityManagerDoesNotFailOthersOrTheRequest() throws Exception {
        String brokenService = "BRK-" + suffix;
        ok(send("POST", "/api/products", """
                {"id": "%s", "name": "Broken fitting", "prices": [{"amount": "50.00", "currency": "GBP"}]}"""
                .formatted(brokenService)), 201);
        ok(send("PUT", "/api/products/" + brokenService + "/service-inventory", "{\"capacityManager\": \"broken\"}"),
                201);
        Instant start = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(1));
        ok(send("POST", "/api/products/" + brokenService + "/slots",
                "{\"start\": \"%s\", \"minutes\": 60, \"count\": 1}".formatted(start)), 200);
        String order = ok(send("POST", "/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s",
                 "PURCHASER": "%s"}, "orderReceiver": "%s", "lines": [{"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}, {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}]}""".formatted(acme, acme, bob, bob, bob, brokenService,
                service)), 201).get("id").stringValue();
        ok(send("POST", "/api/orders/" + order + "/events", "{\"type\": \"OPEN\"}"), 200);
        GATE.set(true);
        BREAK.set(true);
        ok(mvc.get().uri("/api/products/" + service + "/slots").exchange(), 200);
        ok(mvc.get().uri("/api/products/" + service + "/stock").exchange(), 200);
        JsonNode stock = ok(mvc.get().uri("/api/orders/" + order).exchange(), 200).get("stock");
        assertThat(stock).anySatisfy(line -> assertThat(line.get("state").stringValue()).isEqualTo("RESERVED"));
    }
}
