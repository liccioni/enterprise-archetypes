package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.Alerts;
import dev.archetypes.example.kitchen.KitchenRunner;
import dev.archetypes.example.kitchen.TestClock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Looking raises missed-window alerts, so the demo must be fully seeded before anyone can look: a look while it is
 * half written would find days with no run yet and raise a missed window for each (#180). Here someone asks for the
 * open alerts the moment the port opens, with the clock at noon on 5 January 2027 in London, and sees exactly the
 * demo's: the café's failed freezer reading four days ago, Central Kitchen's missed opening two days ago, and today's
 * two openings, whose window ended at nine.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = KitchenRunner.ENABLED + "=true")
class DemoBeforeServingTest {

    static final LocalDate TODAY = LocalDate.parse("2027-01-05");

    static final AtomicReference<JsonNode> FIRST_LOOK = new AtomicReference<>();

    @TestConfiguration
    static class LookAsSoonAsThePortOpens {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T12:00:00Z");
        }

        @Bean
        ApplicationListener<WebServerInitializedEvent> firstLook() {
            return event -> FIRST_LOOK.set(openAlerts(event.getWebServer().getPort()));
        }
    }

    @Autowired
    Alerts alerts;

    @Test
    void theFirstLookSeesOnlyTheDemosAlerts() {
        assertThat(FIRST_LOOK.get()).isNotNull();
        assertThat(FIRST_LOOK.get().valueStream()
                .map(alert -> tuple(alert.get("siteName").asString(), alert.get("checklistName").asString(),
                        alert.get("kind").asString(), LocalDate.parse(alert.get("businessDate").asString())))
                .toList())
                .containsExactlyInAnyOrder(
                        tuple("Harbour Café", "Opening checks", Alerts.FAILED_CHECK, TODAY.minusDays(4)),
                        tuple("Central Kitchen", "Opening checks", Alerts.MISSED_WINDOW, TODAY.minusDays(2)),
                        tuple("Harbour Café", "Opening checks", Alerts.MISSED_WINDOW, TODAY),
                        tuple("Central Kitchen", "Opening checks", Alerts.MISSED_WINDOW, TODAY));
    }

    @Test
    void lookingAgainRaisesNothingMore() {
        assertThat(alerts.list(null, true)).extracting(AlertView::id)
                .containsExactlyInAnyOrderElementsOf(ids(FIRST_LOOK.get()));
    }

    private static List<String> ids(JsonNode alerts) {
        return alerts.valueStream().map(alert -> alert.get("id").asString()).toList();
    }

    private static JsonNode openAlerts(int port) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/kitchen/alerts?open=true"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            return JsonMapper.builder().build().readTree(response.body());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
