package dev.archetypes.example.kitchen;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * What a kitchen app needs without having to say so: errors as RFC 9457 problem details, which the kitchen's API
 * answers with. The property source has the lowest precedence, so an app can still set it otherwise.
 */
public class KitchenDefaults implements EnvironmentPostProcessor {

    static final String SOURCE_NAME = "kitchenDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources()
                .addLast(new MapPropertySource(SOURCE_NAME, Map.of("spring.mvc.problemdetails.enabled", "true")));
    }
}
