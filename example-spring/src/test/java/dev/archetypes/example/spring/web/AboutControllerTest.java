package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
            assertThat(json).extractingPath("$.startedAt").asString()
                    .satisfies(started -> assertThat(Instant.parse(started)).isBefore(before));
        });
    }
}
