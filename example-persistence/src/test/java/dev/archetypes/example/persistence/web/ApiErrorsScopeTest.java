package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A server fault elsewhere in the API, such as a misconfigured bean or a stored row that no longer resolves, stays a
 * server error: only the role controllers turn a missing element or a wrong state into a 404 or 409.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApiErrorsScopeTest.Faulty.class)
class ApiErrorsScopeTest {

    @RestController
    static class Faulty {

        @GetMapping("/test/faulty/state")
        String state() {
            throw new IllegalStateException("no CapacityManager bean named x");
        }

        @GetMapping("/test/faulty/missing")
        String missing() {
            throw new NoSuchElementException("No value present");
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void aWrongStateOutsideTheRoleControllersIsNotAClientError() {
        var result = mvc.get().uri("/test/faulty/state").exchange();
        assertThat(result.getUnresolvedException()).rootCause().isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aMissingElementOutsideTheRoleControllersIsNotANotFound() {
        var result = mvc.get().uri("/test/faulty/missing").exchange();
        assertThat(result.getUnresolvedException()).rootCause().isInstanceOf(NoSuchElementException.class);
    }
}
