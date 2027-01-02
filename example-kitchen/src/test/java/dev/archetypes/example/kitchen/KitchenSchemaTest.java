package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** The kitchen's schema comes from its own Flyway history, after the shared one, and references no shop table. */
@DataJpaTest
class KitchenSchemaTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void theKitchenHistoryAppliedItsMigrationsOnABaselineAtZero() {
        assertThat(jdbc.queryForList(
                        "select \"version\" || ' ' || \"description\" from \"kitchen_schema_history\""
                                + " where \"type\" = 'SQL' and \"success\" order by \"installed_rank\"",
                        String.class))
                .containsExactly("1 kitchen", "2 kitchen types");
        assertThat(jdbc.queryForList(
                        "select \"version\" from \"kitchen_schema_history\" where \"type\" = 'BASELINE'",
                        String.class))
                .containsExactly("0");
        assertThat(jdbc.queryForObject(
                        "select count(*) from \"kitchen_schema_history\" where not \"success\"", Integer.class))
                .isZero();
    }

    @Test
    void theSixKitchenTablesExist() {
        List<String> tables = jdbc.queryForList(
                "select lower(table_name) from information_schema.tables"
                        + " where table_schema = 'PUBLIC' and table_type = 'BASE TABLE' and lower(table_name) like 'kitchen%'",
                String.class);

        assertThat(tables).containsExactlyInAnyOrder(
                "kitchen_schema_history",
                "kitchen_site", "kitchen_checklist", "kitchen_check", "kitchen_run", "kitchen_check_result",
                "kitchen_alert");
    }
}
