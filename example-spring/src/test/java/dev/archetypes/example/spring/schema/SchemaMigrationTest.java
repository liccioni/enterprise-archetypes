package dev.archetypes.example.spring.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.spring.ArchetypesApplication;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;

/** The schema comes from Flyway's migrations, and Hibernate only checks the entities against it. */
@SpringBootTest
class SchemaMigrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Environment environment;

    @Test
    void flywayAppliedTheBaseline() {
        var applied = jdbc.queryForList(
                "select \"version\" || ' ' || \"description\" from \"flyway_schema_history\""
                        + " where \"success\" and \"version\" is not null order by \"installed_rank\"",
                String.class);

        assertThat(applied).first().isEqualTo("1 baseline");
    }

    @Test
    void flywayAppliedEveryMigrationAndNoneFailed() throws Exception {
        var migrations = new PathMatchingResourcePatternResolver()
                .getResources("classpath:db/migration/V*__*.sql").length;
        var applied = jdbc.queryForList(
                "select \"success\" from \"flyway_schema_history\" where \"version\" is not null", Boolean.class);

        assertThat(migrations).isPositive();
        assertThat(applied).hasSize(migrations).containsOnly(true);
    }

    @Test
    void hibernateValidatesRatherThanGenerates() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }

    @Test
    void theMigrationsCreateEveryTableTheEntitiesUse() {
        // Base tables only: Hibernate makes its own temporary tables (hte_*) for bulk operations at run time.
        var tables = jdbc.queryForList(
                "select lower(table_name) from information_schema.tables"
                        + " where table_schema = 'PUBLIC' and table_type = 'BASE TABLE'",
                String.class);

        assertThat(tables).containsExactlyInAnyOrder(
                "flyway_schema_history",
                "party", "party_person_name", "party_organization_name", "party_known_name", "party_address",
                "party_registered_identifier", "retired_party_identifier",
                "product_type", "product_type_mandatory_feature", "product_type_optional_feature",
                "product_type_price", "catalog_entry", "catalog_entry_category", "catalog_entry_product",
                "orders", "order_party", "order_charge", "order_line", "order_line_charge",
                "party_role_type", "party_role_type_constraint", "party_relationship_type",
                "party_relationship_type_constraint", "party_role", "party_relationship",
                "party_role_type_responsibility", "party_capabilities", "assigned_responsibility",
                "inventory_entry", "inventory_entry_purchase_order", "inventory_stock", "reservation_request",
                "used_reservation_identifier",
                "serial_number_high_water", "order_stock_request", "exchange_rate_type", "exchange_rate", "exchange_rate_lock", "unit", "unit_conversion", "product_type_measure",
                "product_type_measure_unit",
                "customer_service_case", "used_communication_identifier",
                "saved_rule_set");
    }

    @Test
    void anEntityWithoutItsTableStopsTheAppFromStarting() {
        var withoutMigrations = new SpringApplicationBuilder(ArchetypesApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.flyway.enabled=false");

        assertThatThrownBy(() -> withoutMigrations.run().close())
                .rootCause()
                .isInstanceOf(SchemaManagementException.class)
                .hasMessageContaining("missing table");
    }
}
