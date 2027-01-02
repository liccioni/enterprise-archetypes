package dev.archetypes.example.kitchen;

import dev.archetypes.example.persistence.SharedPersistenceAutoConfiguration;
import dev.archetypes.example.persistence.migration.ModuleMigrations;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;

/**
 * The kitchen: its entities, repositories and services, and its migrations ({@code db/kitchen}), which the shared
 * module's runner applies after the shared ones. Its package joins the app's for entity and repository scanning. The
 * scan honours type-exclude filters as {@code @SpringBootApplication}'s does, so a test slice such as
 * {@code @DataJpaTest} keeps only what it would have taken from the app's own package.
 */
@AutoConfiguration(after = SharedPersistenceAutoConfiguration.class)
@AutoConfigurationPackage(basePackages = "dev.archetypes.example.kitchen")
@ComponentScan(
        basePackages = "dev.archetypes.example.kitchen",
        excludeFilters = {
            @Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
            @Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class)
        })
public class KitchenAutoConfiguration {

    @Bean
    ModuleMigrations kitchenMigrations() {
        return new ModuleMigrations("kitchen", "classpath:db/kitchen", "kitchen_schema_history", 100);
    }
}
