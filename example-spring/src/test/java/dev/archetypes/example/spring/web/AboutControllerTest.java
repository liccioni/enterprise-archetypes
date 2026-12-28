package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.spring.ArchetypesApplication;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** What is running: the build's version and commit, and when this instance started. */
@SpringBootTest
@AutoConfigureMockMvc
class AboutControllerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void saysWhatIsRunning() {
        Instant before = Instant.now();

        assertThat(mvc.get().uri("/api/about")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.version").asString().matches("\\d+\\.\\d+\\.\\d+");
            assertThat(json).extractingPath("$.commit").asString().isNotBlank();
            assertThat(json).extractingPath("$.inventoryWiring").isEqualTo("direct");
            assertThat(json).extractingPath("$.startedAt").asString()
                    .satisfies(started -> assertThat(Instant.parse(started)).isBefore(before));
        });
    }

    /** The same, started with the events wiring. */
    @Nested
    @SpringBootTest(properties = "archetypes.inventory.wiring=events")
    @AutoConfigureMockMvc
    class WithTheEventsWiring {

        @Autowired
        MockMvcTester mvc;

        @Test
        void saysSo() {
            assertThat(mvc.get().uri("/api/about")).hasStatusOk().bodyJson()
                    .extractingPath("$.inventoryWiring").isEqualTo("events");
        }
    }

    @Test
    void anUnknownWiringStopsTheAppFromStarting() {
        var sideways = new SpringApplicationBuilder(ArchetypesApplication.class)
                .web(WebApplicationType.NONE)
                .properties("archetypes.widget-sale.enabled=false");

        assertThatThrownBy(() -> sideways.run("--archetypes.inventory.wiring=sideways").close())
                .rootCause()
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("archetypes.inventory.wiring must be direct or events: sideways");
    }
}
