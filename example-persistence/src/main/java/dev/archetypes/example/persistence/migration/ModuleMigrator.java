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

    private final List<String> applied;

    public ModuleMigrator(DataSource dataSource, ObjectProvider<ModuleMigrations> modules) {
        this.applied = modules.orderedStream()
                .sorted(Comparator.comparingInt(ModuleMigrations::order).thenComparing(ModuleMigrations::name))
                .peek(module -> Flyway.configure()
                        .dataSource(dataSource)
                        .locations(module.location())
                        .table(module.historyTable())
                        .failOnMissingLocations(false)
                        // Modules share one schema: a later module's history starts in a schema an earlier one filled.
                        // Baseline at 0 so that history's own V1 still runs.
                        .baselineOnMigrate(true)
                        .baselineVersion("0")
                        .load()
                        .migrate())
                .map(ModuleMigrations::name)
                .toList();
    }

    /** The names of the modules migrated, in the order they ran. */
    public List<String> applied() {
        return applied;
    }
}
