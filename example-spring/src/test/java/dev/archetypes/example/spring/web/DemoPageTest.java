package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.spring.WidgetSaleRunner;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * The back office (Phase 14) is served at {@code /}, its client routes fall back to it, and it calls only the API that
 * exists: the paths are collected from the typed clients in {@code example-web/src/api},
 * {@code example-web/src/kitchen} and {@code example-web/src/roles} (inputs of this test, so it reruns when a client
 * changes) and each is answered by the server. The old demo page is gone. The widget sale runs first, as under
 * {@code bootRun}, so the searches find something. What the screens show is checked by hand in a browser.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = WidgetSaleRunner.ENABLED + "=true")
class DemoPageTest {

    private static final Pattern API_PATH = Pattern.compile("['\"`](/api/[^'\"`?$]*)");
    private static final List<Path> CLIENTS = List.of(Path.of("../example-web/src/api"),
            Path.of("../example-web/src/kitchen"), Path.of("../example-web/src/roles"));

    @LocalServerPort
    int port;

    private HttpResponse<String> get(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    private void assertServesTheApp(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("text/html"));
        assertThat(response.body()).contains("<div id=\"root\">");
    }

    @Test
    void theRootServesTheApp() throws Exception {
        assertServesTheApp("/");
    }

    @Test
    void clientRoutesFallBackToTheApp() throws Exception {
        assertServesTheApp("/rules");
        assertServesTheApp("/roles");
        assertServesTheApp("/orders/x");
        assertServesTheApp("/kitchen/sites/x");
    }

    @Test
    void theLegacyPageIsGone() throws Exception {
        assertThat(get("/legacy.html").statusCode()).isEqualTo(404);
    }

    @Test
    void theAppCallsOnlyTheApiThatExists() throws Exception {
        Set<String> called = new TreeSet<>();
        for (Path client : CLIENTS) {
            try (Stream<Path> files = Files.walk(client)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".ts") && !f.toString().endsWith(".test.ts"))
                        .toList()) {
                    Matcher matcher = API_PATH.matcher(Files.readString(file));
                    while (matcher.find()) {
                        called.add(matcher.group(1));
                    }
                }
            }
        }

        assertThat(called).containsExactlyInAnyOrder("/api/about", "/api/parties", "/api/parties/", "/api/orders",
                "/api/orders/", "/api/cases", "/api/cases/", "/api/products", "/api/products/", "/api/role-types",
                "/api/role-types/", "/api/relationship-types", "/api/relationships", "/api/roles", "/api/roles/",
                "/api/rules/parse", "/api/rules/evaluate", "/api/rule-sets", "/api/rule-sets/",
                "/api/capacity-managers", "/api/currencies", "/api/exchange-rate-types", "/api/exchange-rates",
                "/api/exchange-rates/",
                "/api/conversions", "/api/units", "/api/units/describe", "/api/unit-conversions",
                "/api/quantities/convert", "/api/rounding", "/api/cost-per-unit", "/api/kitchen/");
        String acme = URLEncoder.encode("Acme Ltd", StandardCharsets.UTF_8);
        assertThat(get("/api/parties?name=" + acme).body()).contains("\"name\":\"Acme Ltd\"");
        assertThat(get("/api/products?name=Widget").body()).contains("\"id\":\"WIDGET-1\"");
        assertThat(get("/api/products/WIDGET-1/prices?quantity=12").statusCode()).isEqualTo(200);
        assertThat(get("/api/role-types/Employee").statusCode()).isEqualTo(200);
        assertThat(get("/api/role-types").body()).contains("\"name\":\"Employee\"");
        assertThat(get("/api/relationship-types").body()).contains("\"name\":\"Employment\"");
        assertThat(get("/api/rule-sets").body()).contains("\"name\":\"weekday member\"");
        assertThat(get("/api/currencies").body()).contains("\"code\":\"GBP\"");
        assertThat(get("/api/exchange-rates").statusCode()).isEqualTo(200);
        assertThat(get("/api/exchange-rate-types").statusCode()).isEqualTo(200);
        assertThat(get("/api/units").body()).contains("\"symbol\":\"m\"");
        assertThat(get("/api/unit-conversions").statusCode()).isEqualTo(200);
        assertThat(get("/api/about").statusCode()).isEqualTo(200);
        assertThat(get("/api/kitchen/overview").body()).isEqualTo("{\"sites\":[]}");
        assertThat(get("/api/parties").statusCode()).isEqualTo(200);
        assertThat(get("/api/products").statusCode()).isEqualTo(200);
        assertThat(get("/api/orders").statusCode()).isEqualTo(200);
        HttpResponse<String> noOrder = get("/api/orders/no-such-order");
        assertThat(noOrder.statusCode()).isEqualTo(404);
        assertThat(noOrder.headers().firstValue("Content-Type")).contains("application/problem+json");
    }
}
