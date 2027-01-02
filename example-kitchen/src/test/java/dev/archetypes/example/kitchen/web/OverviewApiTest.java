package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.archetypes.example.kitchen.Checklists;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.example.kitchen.TestClock;
import dev.archetypes.example.kitchen.store.AlertEntity;
import dev.archetypes.example.kitchen.store.AlertRepository;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The overview over HTTP: each site's checklists today, and reading it raises missed alerts once. */
@SpringBootTest
@AutoConfigureMockMvc
class OverviewApiTest {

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
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    Checklists checklists;

    @Autowired
    TestClock clock;

    @Autowired
    AlertRepository alerts;

    private String site;
    private String checklist;

    @BeforeEach
    void anOpeningChecklist() {
        clock.set("2027-01-05T07:30:00Z");
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        checklist = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                fixtures.openingChef().name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge"))).id();
    }

    private int openAlerts() throws Exception {
        List<Integer> counts = JsonPath.read(mvc.get().uri("/api/kitchen/overview").exchange().getResponse()
                .getContentAsString(), "$.sites[?(@.id == '" + site + "')].openAlerts");
        return counts.getFirst();
    }

    @Test
    void showsEachChecklistsStatusToday() {
        assertThat(mvc.get().uri("/api/kitchen/overview")).hasStatusOk().bodyJson().satisfies(json -> {
            String mine = "$.sites[?(@.id == '" + site + "')]";
            assertThat(json).extractingPath(mine + ".today").asArray().containsExactly("2027-01-05");
            assertThat(json).extractingPath(mine + ".checklists[0].id").asArray().containsExactly(checklist);
            assertThat(json).extractingPath(mine + ".checklists[0].status").asArray().containsExactly("due");
            assertThat(json).extractingPath(mine + ".checklists[0].lateAndFailed").asArray().containsExactly(false);
            assertThat(json).extractingPath(mine + ".checklists[0].windowEnd").asArray().containsExactly("09:00:00");
            assertThat(json).extractingPath(mine + ".openAlerts").asArray().containsExactly(0);
        });
    }

    @Test
    void readingTheOverviewTwiceRaisesOneMissedAlert() throws Exception {
        clock.set("2027-01-05T09:30:00Z");

        assertThat(openAlerts()).isEqualTo(1);
        assertThat(openAlerts()).isEqualTo(1);
        assertThat(mvc.get().uri("/api/kitchen/alerts?site={site}", site)).hasStatusOk().bodyJson()
                .extractingPath("$.length()").isEqualTo(1);
    }

    @Test
    void readingASiteRaisesItsMissedAlerts() {
        clock.set("2027-01-06T09:30:00Z");

        assertThat(mvc.get().uri("/api/kitchen/sites/{id}", site)).hasStatusOk();

        assertThat(alerts.findBySiteId(site)).extracting(AlertEntity::businessDate)
                .containsExactlyInAnyOrder(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 6));
    }
}
