package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import dev.archetypes.example.kitchen.store.AlertEntity;
import dev.archetypes.example.kitchen.store.AlertRepository;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Two readers racing to raise the same missed-window alert: both find none yet, and the unique key lets one insert.
 * The other takes the key violation to mean "already raised", so whoever is reading the overview sees no error.
 */
@SpringBootTest
class MissedAlertRaceTest {

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T07:30:00Z");
        }
    }

    @MockitoSpyBean
    AlertRepository stored;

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
    private ChecklistEntity checklist;

    @BeforeEach
    void anOpeningChecklistWhoseWindowHasEnded() {
        clock.set("2027-01-05T07:30:00Z");
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        checklist = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                fixtures.openingChef().name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge")));
        clock.set("2027-01-05T10:00:00Z");
    }

    @AfterEach
    void unstub() {
        reset(stored);
    }

    @Test
    void aMissedAlertLostToARaceIsAlreadyRaised() {
        alerts.raiseMissed(site);
        doReturn(List.of()).when(stored).findByChecklistIdAndKind(checklist.id(), Alerts.MISSED_WINDOW);

        alerts.raiseMissed(site);

        assertThat(alerts.list(site, null)).singleElement().satisfies(alert ->
                assertThat(alert.businessDate()).isEqualTo(LocalDate.of(2027, 1, 5)));
    }

    @Test
    void anyOtherIntegrityFailureStillFails() {
        doThrow(new DataIntegrityViolationException("value too long for column note"))
                .when(stored).saveAndFlush(any(AlertEntity.class));

        assertThatThrownBy(() -> alerts.raiseMissed(site))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("too long");
    }
}
