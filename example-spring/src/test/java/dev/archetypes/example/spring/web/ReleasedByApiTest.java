package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.inventory.CapacityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** A service's stock says who releases its slots even when the capacity manager doesn't describe itself (bug #98). */
@SpringBootTest(properties = "spring.application.name=released-by-test")
@AutoConfigureMockMvc
class ReleasedByApiTest {

    @TestConfiguration
    static class Managers {

        @Bean
        CapacityManager everySlot() {
            return (slot, at) -> true;
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void releasedByFallsBackToTheBeanName() {
        String id = "RB-" + UUID.randomUUID().toString().substring(0, 8);
        assertThat(mvc.post().uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "name": "Fitting", "prices": [{"amount": "50.00", "currency": "GBP"}]}""".formatted(id)))
                .hasStatus(201);
        assertThat(mvc.put().uri("/api/products/" + id + "/service-inventory").contentType(MediaType.APPLICATION_JSON)
                .content("{\"capacityManager\": \"everySlot\"}")).hasStatus(201).bodyJson()
                .extractingPath("$.releasedBy").isEqualTo("everySlot");
        assertThat(mvc.get().uri("/api/products/" + id + "/stock")).hasStatusOk().bodyJson()
                .extractingPath("$.releasedBy").isEqualTo("everySlot");
    }
}
