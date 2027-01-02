package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/** The kitchen's defaults sit under everything else, so an app's own setting wins. */
class KitchenDefaultsTest {

    private static final String PROBLEM_DETAILS = "spring.mvc.problemdetails.enabled";

    @Test
    void turnsProblemDetailsOnByDefault() {
        StandardEnvironment environment = new StandardEnvironment();

        new KitchenDefaults().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(PROBLEM_DETAILS)).isEqualTo("true");
    }

    @Test
    void anAppsOwnSettingWins() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("app", Map.of(PROBLEM_DETAILS, "false")));

        new KitchenDefaults().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(PROBLEM_DETAILS)).isEqualTo("false");
    }
}
