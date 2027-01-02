package dev.archetypes.example.persistence.migration;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Turns Boot's own Flyway off unless the app says otherwise: {@link ModuleMigrator} runs one history per module, and
 * Boot's single Flyway would run beside it. The property source has the lowest precedence, so an app can still set
 * {@code spring.flyway.enabled=true}.
 */
public class FlywayOffByDefault implements EnvironmentPostProcessor {

    static final String SOURCE_NAME = "flywayOffByDefault";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources()
                .addLast(new MapPropertySource(SOURCE_NAME, Map.of("spring.flyway.enabled", "false")));
    }
}
