package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

/**
 * The console is a plain servlet, outside MockMvc's dispatcher, so these tests start a real server and ask it over
 * HTTP. The dev-profile test is what makes the default one mean something: the same request that is refused by
 * default is answered under {@code dev}.
 */
class H2ConsoleTest {

    static int status(int port) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/h2-console/"))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
    class ByDefault {

        @LocalServerPort
        int port;

        @Autowired
        Environment environment;

        @Test
        void theConsoleIsNotThere() throws Exception {
            assertThat(environment.getProperty("spring.h2.console.enabled")).isEqualTo("false");
            assertThat(status(port)).isEqualTo(404);
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
    @ActiveProfiles("dev")
    class UnderTheDevProfile {

        @LocalServerPort
        int port;

        @Autowired
        Environment environment;

        @Autowired
        ServletWebServerApplicationContext context;

        @Test
        void theConsoleIsServedOnLocalhostOnly() throws Exception {
            // The address Tomcat's connector actually bound, not just the property asking for it.
            TomcatWebServer server = (TomcatWebServer) context.getWebServer();
            Object bound = server.getTomcat().getConnector().getProperty("address");
            assertThat(bound).isInstanceOfSatisfying(java.net.InetAddress.class,
                    address -> assertThat(address.isLoopbackAddress()).isTrue());
            assertThat(environment.getProperty("spring.h2.console.settings.web-allow-others")).isEqualTo("false");
            assertThat(status(port)).isEqualTo(200);
        }
    }
}
