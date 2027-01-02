package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

/** The slot sale horizon is a startup property (archetypes.slots.sale-horizon-days, 14 by default). */
@SpringBootTest(properties = "archetypes.slots.sale-horizon-days=30")
@AutoConfigureMockMvc
class WideHorizonServiceStockApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    @Test
    void aConfiguredHorizonPutsLaterSlotsOnSaleAndIsShownInReleasedBy() throws Exception {
        String id = "H-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.post().uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "name": "%s", "prices": [{"amount": "45.00", "currency": "GBP"}]}
                """.formatted(id, id)).exchange();
        mvc.put().uri("/api/products/" + id + "/service-inventory").contentType(MediaType.APPLICATION_JSON)
                .content("{\"capacityManager\": \"twoWeeksAhead\"}").exchange();
        for (int days : new int[] {20, 40}) {
            Instant start = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(days));
            mvc.post().uri("/api/products/" + id + "/slots").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"start\": \"%s\", \"minutes\": 120, \"count\": 1}".formatted(start)).exchange();
        }
        var stock = JSON.readTree(mvc.get().uri("/api/products/" + id + "/stock").exchange().getResponse()
                .getContentAsString());
        assertThat(stock.get("available").intValue()).isEqualTo(1);
        assertThat(stock.get("heldBack").intValue()).isEqualTo(1);
        assertThat(stock.get("releasedBy").stringValue()).isEqualTo("Puts a slot on sale 30 days before it starts");
    }
}
