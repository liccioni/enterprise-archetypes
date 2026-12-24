package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.servlet.resource.CachingResourceResolver;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

/**
 * The back office (Phase 14) routes on the client: a path such as {@code /orders/123} has no file behind it, so the
 * server answers it with the app's {@code index.html}, which then shows the right screen. The API and real files are
 * left alone.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SpaForwardTest {

    @LocalServerPort
    int port;

    @Autowired
    @Qualifier("resourceHandlerMapping")
    SimpleUrlHandlerMapping resources;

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
    void aClientRouteServesTheApp() throws Exception {
        assertServesTheApp("/orders/123");
    }

    @Test
    void aNestedClientRouteServesTheApp() throws Exception {
        assertServesTheApp("/parties/abc");
    }

    @Test
    void anUnknownApiPathIsStillJson404() throws Exception {
        HttpResponse<String> response = get("/api/nope");
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type")).contains("application/problem+json");
    }

    @Test
    void aFileIsServedAsAFile() throws Exception {
        HttpResponse<String> response = get("/favicon.svg");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("image/svg+xml"));
        assertThat(response.body()).startsWith("<svg");
    }

    @Test
    void aMissingFileIs404() throws Exception {
        assertThat(get("/assets/missing.js").statusCode()).isEqualTo(404);
    }

    /** Every client route resolves to index.html; a cache keyed by path would grow by one entry per distinct route. */
    @Test
    void theFallbackIsNotBehindACache() {
        ResourceHttpRequestHandler handler = (ResourceHttpRequestHandler) resources.getUrlMap().get("/**");
        assertThat(handler.getResourceResolvers()).noneMatch(CachingResourceResolver.class::isInstance);
    }

    @Test
    void thePageIsNeverServedFromAHeuristicCache() throws Exception {
        for (String path : new String[] {"/", "/orders/123"}) {
            HttpResponse<String> response = get(path);
            assertThat(response.headers().firstValue("Cache-Control")).hasValueSatisfying(
                    value -> assertThat(value).contains("no-cache"));
            assertThat(response.headers().firstValue("Last-Modified")).isEmpty();
        }
    }

    @Test
    void theHashedAssetsAreCachedForLong() throws Exception {
        Matcher script = Pattern.compile("src=\"(/assets/[^\"]+\\.js)\"").matcher(get("/").body());
        assertThat(script.find()).as("index.html names a script under /assets").isTrue();
        HttpResponse<String> response = get(script.group(1));
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).hasValueSatisfying(value -> {
            assertThat(value).contains("max-age=31536000");
            assertThat(value).contains("immutable");
        });
    }

    @Test
    void theApiIsNotGivenTheAssetCacheHeaders() throws Exception {
        HttpResponse<String> response = get("/api/nope");
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).doesNotContain("immutable");
    }
}
