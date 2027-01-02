package dev.archetypes.e2e;

import dev.archetypes.example.persistence.migration.ModuleMigrator;
import io.cucumber.java.Before;

/** Every scenario starts from an empty schema, migrated afresh, so none depends on another's data or order. */
public class Hooks {

    private final ModuleMigrator migrator;

    public Hooks(ModuleMigrator migrator) {
        this.migrator = migrator;
    }

    @Before(order = 0)
    public void emptySchema() {
        migrator.cleanAndMigrateAll();
    }
}
