package dev.archetypes.example.persistence.migration;

/**
 * One module's database migrations: a Flyway location with its own history table, so modules migrate independently.
 * Any module contributes one as a bean; {@link ModuleMigrator} applies them all, lowest {@code order} first.
 * Every module after the first is baselined at version 0 in the shared schema, so a module's {@code V0} scripts never
 * run: start at {@code V1}.
 *
 * @param name         the module's name; not blank, and breaks ties between equal orders
 * @param location     the Flyway location holding the module's scripts, such as {@code classpath:db/shop}
 * @param historyTable the module's own Flyway history table
 * @param order        where the module runs among the others; lower runs first
 */
public record ModuleMigrations(String name, String location, String historyTable, int order) {

    public ModuleMigrations {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("a module's migrations need a name");
        }
    }
}
