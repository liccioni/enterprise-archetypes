package dev.archetypes.example.sharedonly;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.persistence.party.JpaPartyManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/** The shared module, started as an app of its own with nothing from the shop: a kitchen-only app would look like this. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = SharedOnlyApplicationTest.SharedOnlyApplication.class,
        properties = "spring.mvc.problemdetails.enabled=true")
class SharedOnlyApplicationTest {

    private static final String SHOP = "dev.archetypes.example.".concat("spring.");

    @SpringBootApplication
    static class SharedOnlyApplication {}

    @Autowired
    ApplicationContext context;

    @Autowired
    DataSource dataSource;

    @LocalServerPort
    int port;

    @Test
    void startsWithOnlyTheSharedModule() {
        assertThat(context.getBeansOfType(JpaPartyManager.class)).hasSize(1);
        assertThat(Arrays.stream(context.getBeanDefinitionNames())
                        .map(name -> context.getType(name))
                        .filter(type -> type != null)
                        .filter(type -> type.getName().startsWith(SHOP)))
                .isEmpty();
    }

    @Test
    void servesParties() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> created = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/parties"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"kind": "ORGANIZATION", "name": "Widget Wholesale", "description": "buys in bulk"}
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(created.statusCode()).isEqualTo(201);

        HttpResponse<String> listed = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/parties")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(listed.statusCode()).isEqualTo(200);
        assertThat(listed.body()).contains("Widget Wholesale");
    }

    @Test
    void ranOnlyTheSharedHistory() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThat(tableCount(jdbc, "FLYWAY_SCHEMA_HISTORY")).isEqualTo(1);
        assertThat(tableCount(jdbc, "SHOP_SCHEMA_HISTORY")).isZero();
    }

    private static int tableCount(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject(
                "select count(*) from information_schema.tables where upper(table_name) = ?", Integer.class, name);
    }
}
