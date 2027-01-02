package dev.archetypes.example.persistence.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:migrations;DB_CLOSE_DELAY=-1")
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
    ApplicationContext context;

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
        assertThat(migrator.applied()).containsExactly("shared", "first", "second");
    }

    @Test
    void aBlankNameIsRefused() {
        assertThatThrownBy(() -> new ModuleMigrations(" ", "classpath:x", "t", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ModuleMigrations(null, "classpath:x", "t", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
