package dev.archetypes.example.persistence;

import dev.archetypes.example.persistence.migration.ModuleMigrations;
import dev.archetypes.example.persistence.migration.ModuleMigrator;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.jpa.autoconfigure.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;

/**
 * The storage every example app shares: its entities, repositories and managers, the shared module's migrations and
 * the runner that applies all modules'. Its package joins the app's for entity and repository scanning. The scan
 * honours type-exclude filters as {@code @SpringBootApplication}'s does, so a test slice such as {@code @DataJpaTest}
 * keeps only what it would have taken from the app's own package.
 */
@AutoConfiguration
@AutoConfigurationPackage(basePackages = "dev.archetypes.example.persistence")
@ComponentScan(
        basePackages = "dev.archetypes.example.persistence",
        excludeFilters = {
            @Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
            @Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class),
            @Filter(type = FilterType.REGEX, pattern = "dev\\.archetypes\\.example\\.persistence\\.migration\\..*")
        })
public class SharedPersistenceAutoConfiguration {

    @Bean
    ModuleMigrations sharedMigrations() {
        return new ModuleMigrations("shared", "classpath:db/shared", "flyway_schema_history", 0);
    }

    @Bean
    ModuleMigrator moduleMigrator(DataSource dataSource, ObjectProvider<ModuleMigrations> modules) {
        return new ModuleMigrator(dataSource, modules);
    }

    /** The schema is migrated before Hibernate starts. */
    @Bean
    static MigratorBeforeEntityManagerFactory entityManagerFactoryDependsOnModuleMigrator() {
        return new MigratorBeforeEntityManagerFactory();
    }

    static class MigratorBeforeEntityManagerFactory extends EntityManagerFactoryDependsOnPostProcessor {
        MigratorBeforeEntityManagerFactory() {
            super(ModuleMigrator.class);
        }
    }
}
