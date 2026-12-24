package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Which paths the back office routes itself, and which the server keeps (Phase 14). */
class SpaForwardRoutesTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "api, false",
            "api/x, false",
            "apiary/x, true",
            "h2-console, false",
            "h2-console/x, false",
            "orders/a.b/c, true",
            "orders/v1.2, false",
            "orders/123, true",
            "'', true",
    })
    void decidesWhoseRouteItIs(String path, boolean clientRoute) {
        assertThat(SpaForward.isClientRoute(path)).isEqualTo(clientRoute);
    }
}
