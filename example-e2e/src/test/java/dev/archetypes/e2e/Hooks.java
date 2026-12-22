package dev.archetypes.e2e;

import io.cucumber.java.Before;
import org.flywaydb.core.Flyway;

/** Every scenario starts from an empty schema, migrated afresh, so none depends on another's data or order. */
public class Hooks {

    private final Flyway flyway;

    public Hooks(Flyway flyway) {
        this.flyway = flyway;
    }

    @Before(order = 0)
    public void emptySchema() {
        flyway.clean();
        flyway.migrate();
    }
}
