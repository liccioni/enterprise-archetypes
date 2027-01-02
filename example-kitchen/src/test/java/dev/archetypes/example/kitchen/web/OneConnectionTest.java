package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.kitchen.Alerts;
import dev.archetypes.example.kitchen.Checklists;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.example.kitchen.Overview;
import dev.archetypes.example.kitchen.TestClock;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.example.kitchen.web.OverviewView.SiteOverview;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * A first look raises missed-window alerts, each in a transaction of its own. It mustn't need a second pooled
 * connection while the reader holds one, or concurrent first looks starve the pool: with a pool of two, one of them
 * held elsewhere, and a short wait for a connection, every way of looking still works.
 */
@SpringBootTest(properties = {
    "spring.datasource.hikari.maximum-pool-size=2",
    "spring.datasource.hikari.connection-timeout=250"
})
@AutoConfigureMockMvc
class OneConnectionTest {

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T07:30:00Z");
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    DataSource dataSource;

    @Autowired
    Overview overview;

    @Autowired
    Alerts alerts;

    @Autowired
    Checklists checklists;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Autowired
    TestClock clock;

    private String site;

    @BeforeEach
    void anOpeningChecklistWhoseWindowHasEnded() {
        clock.set("2027-01-05T07:30:00Z");
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                fixtures.openingChef().name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge")));
        clock.set("2027-01-05T10:00:00Z");
    }

    @Test
    void theOverview() throws SQLException {
        try (Connection held = dataSource.getConnection()) {
            assertThat(overview.overview().sites()).filteredOn(found -> found.id().equals(site))
                    .singleElement().extracting(SiteOverview::openAlerts).isEqualTo(1L);
        }
    }

    @Test
    void theAlerts() throws SQLException {
        try (Connection held = dataSource.getConnection()) {
            assertThat(alerts.list(site, true)).singleElement()
                    .extracting(AlertView::kind).isEqualTo(Alerts.MISSED_WINDOW);
        }
    }

    @Test
    void theSite() throws SQLException {
        try (Connection held = dataSource.getConnection()) {
            assertThat(mvc.get().uri("/api/kitchen/sites/{id}", site)).hasStatusOk();
        }
        assertThat(alerts.openCount(site)).isEqualTo(1);
    }
}
