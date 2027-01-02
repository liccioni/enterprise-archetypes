package dev.archetypes.example.persistence.migration;

import java.util.Comparator;
import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Applies every module's {@link ModuleMigrations}, one Flyway history each, in order. The JPA
 * {@code EntityManagerFactory} depends on this bean, so the schema is ready before Hibernate starts.
 */
public class ModuleMigrator {

    private final DataSource dataSource;
    private final List<ModuleMigrations> modules;

    public ModuleMigrator(DataSource dataSource, ObjectProvider<ModuleMigrations> modules) {
        this.dataSource = dataSource;
        this.modules = modules.stream()
                .sorted(Comparator.comparingInt(ModuleMigrations::order).thenComparing(ModuleMigrations::name))
                .toList();
        migrateAll();
    }

    /** The names of the modules, in the order they run. */
    public List<String> orderOfRun() {
        return modules.stream().map(ModuleMigrations::name).toList();
    }

    /** Empties the schema, histories included, then runs every module's migrations again, as at start-up. */
    public void cleanAndMigrateAll() {
        Flyway.configure()
                .dataSource(dataSource)
                .cleanDisabled(false)
                .load()
                .clean();
        migrateAll();
    }

    private void migrateAll() {
        for (int i = 0; i < modules.size(); i++) {
            ModuleMigrations module = modules.get(i);
            Flyway.configure()
                    .dataSource(dataSource)
                    .locations(module.location())
                    .table(module.historyTable())
                    .failOnMissingLocations(false)
                    // Modules share one schema, so every module after the first finds it filled by an earlier one and
                    // baselines at 0 (its V1 still runs). The first runs on an empty schema and keeps Flyway's check.
                    .baselineOnMigrate(i > 0)
                    .baselineVersion("0")
                    .load()
                    .migrate();
        }
    }
}
