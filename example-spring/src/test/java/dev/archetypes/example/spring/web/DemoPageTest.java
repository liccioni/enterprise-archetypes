package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.spring.WidgetSaleRunner;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * The demo page (Phases 8 and 10): served at {@code /legacy.html} while the back office (Phase 14) takes over {@code /},
 * it calls only the API that exists, and never turns data into markup (Decision 4). The widget sale runs first, as
 * under {@code bootRun}, so the page's example searches find something. What it shows is checked by hand in a browser.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = WidgetSaleRunner.ENABLED + "=true")
class DemoPageTest {

    private static final Pattern API_PATH = Pattern.compile("['\"`](/api/[^'\"`?$]*)");

    @LocalServerPort
    int port;

    private HttpResponse<String> get(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    private String page() throws Exception {
        HttpResponse<String> response = get("/legacy.html");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("text/html"));
        return response.body();
    }

    @Test
    void theLegacyPathServesThePage() throws Exception {
        assertThat(page()).contains("<title>Enterprise Archetypes demo</title>");
    }

    @Test
    void theRootServesTheApp() throws Exception {
        HttpResponse<String> response = get("/");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("text/html"));
        assertThat(response.body()).contains("<div id=\"root\">");
    }

    @Test
    void thePageCallsOnlyTheApiThatExists() throws Exception {
        Set<String> called = new TreeSet<>();
        Matcher matcher = API_PATH.matcher(page());
        while (matcher.find()) {
            called.add(matcher.group(1));
        }

        assertThat(called).containsExactlyInAnyOrder("/api/about", "/api/parties", "/api/parties/", "/api/orders",
                "/api/orders/", "/api/products", "/api/products/", "/api/products/WIDGET-1", "/api/role-types/",
                "/api/role-types/Employee", "/api/roles/", "/api/rules/parse",
                "/api/rules/evaluate", "/api/rule-sets", "/api/rule-sets/");
        String acme = URLEncoder.encode("Acme Ltd", StandardCharsets.UTF_8);
        assertThat(get("/api/parties?name=" + acme).body()).contains("\"name\":\"Acme Ltd\"");
        assertThat(get("/api/products?name=Widget").body()).contains("\"id\":\"WIDGET-1\"");
        assertThat(get("/api/products/WIDGET-1/prices?quantity=12").statusCode()).isEqualTo(200);
        HttpResponse<String> noOrder = get("/api/orders/no-such-order");
        assertThat(noOrder.statusCode()).isEqualTo(404);
        assertThat(noOrder.headers().firstValue("Content-Type")).contains("application/problem+json");
    }

    @Test
    void hasARulesTab() throws Exception {
        assertThat(page()).contains("data-tab=\"rules\"", "data-panel=\"rules\"", "// ---- rule blocks (pure) ----");
        assertThat(get("/api/rule-sets").body()).contains("\"name\":\"weekday member\"");
        assertThat(get("/api/role-types/Employee").statusCode()).isEqualTo(200);
    }

    @Test
    void dataNeverBecomesMarkup() throws Exception {
        assertThat(page()).doesNotContain("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write");
    }
}
