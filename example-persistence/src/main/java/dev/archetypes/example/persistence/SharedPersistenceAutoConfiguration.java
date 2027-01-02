package dev.archetypes.example.persistence;

import dev.archetypes.example.persistence.migration.ModuleMigrations;
import dev.archetypes.example.persistence.migration.ModuleMigrator;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.jpa.autoconfigure.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;

/** The storage every example app shares: the shared module's migrations and the runner that applies all modules'. */
@AutoConfiguration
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
