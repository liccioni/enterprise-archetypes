package dev.archetypes.example.persistence.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:migrations-${random.uuid};DB_CLOSE_DELAY=-1")
class ModuleMigrationsTest {

    @SpringBootApplication
    static class TestApp {
        @Bean
        ModuleMigrations second() {
            return new ModuleMigrations("second", "classpath:db/test-second", "second_history", 20);
        }

        @Bean
        ModuleMigrations first() {
            return new ModuleMigrations("first", "classpath:db/test-first", "first_history", 10);
        }
    }

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ConfigurableApplicationContext context;

    @Autowired
    Environment environment;

    @Autowired
    ModuleMigrator migrator;

    @Test
    void migrationsRunInOrder() {
        for (String table : new String[] {"first_history", "second_history"}) {
            assertThat(jdbc.queryForObject(
                            "select count(*) from \"" + table + "\" where \"success\" = true and \"type\" = 'SQL'", Integer.class))
                    .isEqualTo(1);
        }
        Timestamp first = jdbc.queryForObject("select max(\"installed_on\") from \"first_history\"", Timestamp.class);
        Timestamp second = jdbc.queryForObject("select max(\"installed_on\") from \"second_history\"", Timestamp.class);
        assertThat(first).isBeforeOrEqualTo(second);
    }

    @Test
    void bootsOwnFlywayIsOff() {
        assertThat(context.getBeanNamesForType(Flyway.class)).isEmpty();
        assertThat(environment.getProperty("spring.flyway.enabled")).isEqualTo("false");
    }

    @Test
    void sharedHistoryRunsFirst() {
        assertThat(migrator.orderOfRun()).containsExactly("shared", "first", "second");
    }

    @Test
    void laterHistoriesAreBaselinedAtZeroAndTheFirstIsNot() {
        for (String table : new String[] {"first_history", "second_history"}) {
            assertThat(jdbc.queryForObject(
                            "select count(*) from \"" + table + "\" where \"type\" = 'BASELINE' and \"version\" = '0'",
                            Integer.class))
                    .isEqualTo(1);
        }
        assertThat(jdbc.queryForObject(
                        "select count(*) from \"flyway_schema_history\" where \"type\" = 'BASELINE'", Integer.class))
                .isZero();
    }

    @Test
    void sharedHistoryHasTheFourSharedMigrations() {
        assertThat(jdbc.queryForList(
                        "select \"version\" || ' ' || \"description\" from \"flyway_schema_history\""
                                + " where \"type\" = 'SQL' and \"success\" order by \"installed_rank\"",
                        String.class))
                .containsExactly("1 parties", "2 party relationship", "3 responsibilities and capabilities",
                        "4 saved rule sets");
        assertThat(jdbc.queryForObject(
                        "select count(*) from \"flyway_schema_history\" where \"type\" = 'SQL' and not \"success\"",
                        Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject(
                        "select count(*) from \"flyway_schema_history\" where \"type\" = 'BASELINE'", Integer.class))
                .isZero();
    }

    @Test
    void theEntityManagerFactoryWaitsForTheMigrator() {
        assertThat(context.getBeanFactory().getBeanDefinition("entityManagerFactory").getDependsOn())
                .contains("moduleMigrator");
    }

    @Test
    void cleanAndMigrateAllRebuildsEveryHistory() {
        jdbc.update("insert into first_table (id) values (1)");

        migrator.cleanAndMigrateAll();

        assertThat(jdbc.queryForObject("select count(*) from first_table", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from second_table", Integer.class)).isZero();
        migrationsRunInOrder();
        laterHistoriesAreBaselinedAtZeroAndTheFirstIsNot();
    }

    @Test
    void aBlankNameIsRefused() {
        assertThatThrownBy(() -> new ModuleMigrations(" ", "classpath:x", "t", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ModuleMigrations(null, "classpath:x", "t", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
