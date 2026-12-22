package dev.archetypes.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.java.en.Then;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;

/** Checks on what the app stored, read straight from its tables. */
public class DatabaseSteps {

    private static final Pattern IDENTIFIER = Pattern.compile("[a-z_]+");

    private final JdbcTemplate jdbc;
    private final World world;

    public DatabaseSteps(JdbcTemplate jdbc, World world) {
        this.jdbc = jdbc;
        this.world = world;
    }

    /** Table and column names come from feature files, not users, but are still checked before they reach SQL. */
    private static String name(String identifier) {
        assertThat(identifier).matches(IDENTIFIER);
        return identifier;
    }

    @Then("the database has {int} row(s) in {word}")
    public void rows(int count, String table) {
        assertThat(jdbc.queryForObject("select count(*) from " + name(table), Integer.class)).isEqualTo(count);
    }

    @Then("the database has {int} row(s) in {word} where {word} is {string}")
    public void rowsWhere(int count, String table, String column, String value) {
        assertThat(jdbc.queryForObject("select count(*) from " + name(table) + " where " + name(column) + " = ?",
                Integer.class, world.expand(value))).isEqualTo(count);
    }

    @Then("the stored {word} {string} has {word} {string}")
    public void stored(String table, String id, String column, String value) {
        assertThat(jdbc.queryForObject("select " + name(column) + " from " + name(table) + " where id = ?",
                String.class, world.expand(id))).isEqualTo(world.expand(value));
    }

    @Then("the stored {word} {string} has {word} containing {string}")
    public void storedContains(String table, String id, String column, String part) {
        assertThat(jdbc.queryForObject("select " + name(column) + " from " + name(table) + " where id = ?",
                String.class, world.expand(id))).contains(world.expand(part));
    }
}
