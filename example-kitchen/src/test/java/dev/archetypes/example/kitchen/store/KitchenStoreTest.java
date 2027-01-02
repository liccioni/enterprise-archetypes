package dev.archetypes.example.kitchen.store;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Every kitchen entity stores and reloads field for field, and the schema keeps its unique keys and party links. */
@DataJpaTest
class KitchenStoreTest {

    private static final String BUSINESS = "b0000000-0000-4000-8000-000000000001";
    private static final String SITE_PARTY = "b0000000-0000-4000-8000-000000000002";
    private static final String CHEF = "b0000000-0000-4000-8000-000000000003";
    private static final String MANAGER = "b0000000-0000-4000-8000-000000000004";
    private static final LocalDate DAY = LocalDate.of(2027, 1, 4);
    private static final Instant AT = Instant.parse("2027-01-04T07:30:00Z");

    @Autowired
    TestEntityManager entities;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SiteRepository sites;

    @Autowired
    ChecklistRepository checklists;

    @Autowired
    CheckRepository checks;

    @Autowired
    RunRepository runs;

    @Autowired
    CheckResultRepository checkResults;

    @Autowired
    AlertRepository alerts;

    private SiteEntity site;
    private ChecklistEntity checklist;

    @BeforeEach
    void partiesSiteAndChecklist() {
        long seq = 1;
        for (String party : new String[] {BUSINESS, SITE_PARTY, CHEF, MANAGER}) {
            jdbc.update("insert into party (id, seq, kind) values (?, ?, 'PERSON')", party, seq++);
        }
        site = sites.saveAndFlush(new SiteEntity("s1", SITE_PARTY, BUSINESS, "Europe/London"));
        checklist = checklists.saveAndFlush(new ChecklistEntity(
                "c1", site.id, "Opening", LocalTime.of(7, 0), LocalTime.of(9, 30), "Opening chef", DAY));
    }

    private <T> T reloaded(Class<T> type, Object id) {
        entities.flush();
        entities.clear();
        return entities.find(type, id);
    }

    @Test
    void aSiteComesBack() {
        assertSameFields(reloaded(SiteEntity.class, "s1"), site);
    }

    @Test
    void aChecklistComesBack() {
        assertSameFields(reloaded(ChecklistEntity.class, "c1"), checklist);
    }

    @Test
    void aCheckComesBack() {
        CheckEntity check = checks.save(new CheckEntity("k1", "c1", 1, "Fridge at or below 5C", "Check fridge"));

        assertSameFields(reloaded(CheckEntity.class, "k1"), check);
    }

    @Test
    void aRunAndItsResultComeBack() {
        checks.save(new CheckEntity("k1", "c1", 1, "Fridge at or below 5C", "Check fridge"));
        RunEntity run = runs.save(new RunEntity("r1", "c1", DAY, CHEF, AT, "{\"fridgeTemp\": 4}"));
        CheckResultEntity result = checkResults.save(new CheckResultEntity("x1", "r1", "k1", true, "{}"));

        RunEntity found = reloaded(RunEntity.class, "r1");
        assertSameFields(found, run);
        assertThat(found.signedOffBy).isNull();
        assertSameFields(entities.find(CheckResultEntity.class, "x1"), result);
    }

    @Test
    void anAlertComesBack() {
        AlertEntity alert = alerts.save(new AlertEntity("a1", "s1", "MISSED", "c1", DAY, null, AT, null));

        AlertEntity found = reloaded(AlertEntity.class, "a1");
        assertSameFields(found, alert);
        assertThat(found.resolvedAt).isNull();
    }

    @Test
    void aChecklistHasOneRunPerBusinessDate() {
        runs.saveAndFlush(new RunEntity("r1", "c1", DAY, CHEF, AT, "{}"));

        assertThatThrownBy(() -> runs.saveAndFlush(new RunEntity("r2", "c1", DAY, CHEF, AT, "{}")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aRunIsRecordedByAParty() {
        assertThatThrownBy(() -> runs.saveAndFlush(new RunEntity("r1", "c1", DAY, "nobody", AT, "{}")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aChecklistHasOneAlertOfAKindPerBusinessDate() {
        alerts.saveAndFlush(new AlertEntity("a1", "s1", "MISSED", "c1", DAY, null, AT, null));

        assertThatThrownBy(() -> alerts.saveAndFlush(new AlertEntity("a2", "s1", "MISSED", "c1", DAY, null, AT, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aRunHasOneResultPerCheck() {
        checks.save(new CheckEntity("k1", "c1", 1, "Fridge at or below 5C", "Check fridge"));
        runs.save(new RunEntity("r1", "c1", DAY, CHEF, AT, "{}"));
        checkResults.saveAndFlush(new CheckResultEntity("x1", "r1", "k1", true, "{}"));

        assertThatThrownBy(() -> checkResults.saveAndFlush(new CheckResultEntity("x2", "r1", "k1", false, "{}")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
