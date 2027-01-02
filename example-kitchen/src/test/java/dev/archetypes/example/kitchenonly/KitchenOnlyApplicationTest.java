package dev.archetypes.example.kitchenonly;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.kitchen.KitchenClock;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.util.Arrays;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The kitchen started as an app of its own, with the library and the shared storage but nothing from the shop. It
 * sets no properties: what a kitchen-only app needs, the kitchen's auto-configuration provides.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = KitchenOnlyApplicationTest.KitchenOnlyApplication.class)
class KitchenOnlyApplicationTest {

    private static final String SHOP = "dev.archetypes.example.".concat("spring.");

    @SpringBootApplication
    static class KitchenOnlyApplication {}

    @Autowired
    ApplicationContext context;

    @Autowired
    DataSource dataSource;

    @Autowired
    Environment environment;

    @Autowired
    PartyRelationshipManager manager;

    @Test
    void startsWithTheKitchenAndNothingFromTheShop() {
        assertThat(context.getBeansOfType(KitchenClock.class)).hasSize(1);
        assertThat(Arrays.stream(context.getBeanDefinitionNames())
                        .map(name -> context.getType(name))
                        .filter(type -> type != null)
                        .filter(type -> type.getName().startsWith(SHOP)))
                .isEmpty();
    }

    @Test
    void ranTheSharedAndKitchenHistoriesOnly() {
        List<String> histories = new JdbcTemplate(dataSource).queryForList(
                "select lower(table_name) from information_schema.tables where lower(table_name) like '%schema_history'",
                String.class);

        assertThat(histories).containsExactlyInAnyOrder("flyway_schema_history", "kitchen_schema_history");
    }

    @Test
    void errorsAreProblemDetails() {
        assertThat(environment.getProperty("spring.mvc.problemdetails.enabled")).isEqualTo("true");
    }

    @Test
    void hasTheKitchenTypesItsMigrationsSeed() {
        assertThat(manager.findRoleType("Kitchen business")).isPresent();
        assertThat(manager.findRoleType("Kitchen site")).isPresent();
        assertThat(manager.findRoleType("Kitchen staff")).isPresent();
        assertThat(manager.findRelationshipType("Site of")).isPresent();
        assertThat(manager.findRelationshipType("Works at")).isPresent();
        assertThat(manager.findRoleType("Kitchen manager")).isPresent();
        // The chefs' types are reference data too, seeded whether or not the demo runs; nothing of the shop's is.
        assertThat(manager.findRoleType("Opening chef")).isPresent();
        assertThat(manager.findRoleType("Closing chef")).isPresent();
        assertThat(manager.findRoleType("Employee")).isEmpty();
        assertThat(manager.findRoleType("Customer")).isEmpty();
    }
}
