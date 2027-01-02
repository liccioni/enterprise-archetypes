package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.ChecklistRepository;
import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.ChecklistView;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Checklists whose checks are responsibilities of a role type, each with a rule (Call 2). */
@SpringBootTest
class ChecklistsTest {

    private static final LocalTime SEVEN = LocalTime.of(7, 0);
    private static final LocalTime NINE = LocalTime.of(9, 0);

    /** Late on 5 January in UTC, which is already the 6th in Berlin. */
    @TestConfiguration
    static class LateEvening {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2027-01-05T23:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    Checklists checklists;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    ChecklistRepository checklistRows;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    private KitchenFixtures fixtures;
    private SiteEntity site;
    private String chef;

    @BeforeEach
    void siteAndRoleType() {
        fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/Berlin"));
        chef = fixtures.openingChef().name();
    }

    private List<NewCheck> openingChecks() {
        return List.of(new NewCheck("Fridge at or below 5C", "Check fridge"),
                new NewCheck("Freezer at or below -18C", "Check freezer"),
                new NewCheck("Hand wash stocked", "Check hand wash"));
    }

    @Test
    void aChecklistKeepsItsChecksInOrderWithTheirRules() {
        ChecklistEntity created = checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, openingChecks());

        assertThat(created.createdOn()).isEqualTo(LocalDate.of(2027, 1, 6));
        ChecklistView view = checklists.view(created.id());
        assertThat(view.site()).isEqualTo(site.id());
        assertThat(view.name()).isEqualTo("Opening checks");
        assertThat(view.windowStart()).isEqualTo(SEVEN);
        assertThat(view.windowEnd()).isEqualTo(NINE);
        assertThat(view.roleType()).isEqualTo(chef);
        assertThat(view.createdOn()).isEqualTo(LocalDate.of(2027, 1, 6));
        assertThat(view.checks()).extracting(check -> check.position(), check -> check.label(),
                        check -> check.responsibility())
                .containsExactly(
                        tuple(1, "Fridge at or below 5C", "Check fridge"),
                        tuple(2, "Freezer at or below -18C", "Check freezer"),
                        tuple(3, "Hand wash stocked", "Check hand wash"));
        assertThat(view.checks().getFirst().rule().get("name").asString()).isEqualTo("fridge cold");
        assertThat(checklists.ofSite(site.id())).extracting(ChecklistView::id).containsExactly(created.id());
    }

    @Test
    void aCheckMustNameAResponsibilityOfTheRoleType() {
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("Oven clean", "Clean oven"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Clean oven")
                .hasMessageContaining(chef);
    }

    @Test
    void aCheckMustBeAMandatoryResponsibility() {
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("Junior trained", "Train juniors"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Train juniors is an optional responsibility of " + chef + "; a check must be a mandatory one");
    }

    @Test
    void aNameTakenInTheDatabaseIsAConflict() {
        checklistRows.saveAndFlush(new ChecklistEntity("taken-" + fixtures.suffix, site.id(), "Opening checks", SEVEN,
                NINE, chef, LocalDate.of(2027, 1, 1)));

        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, openingChecks()))
                .isInstanceOf(KitchenConflictException.class)
                .hasMessage("the site already has a checklist named Opening checks");
        assertThat(checklists.ofSite(site.id())).extracting(ChecklistView::id)
                .containsExactly("taken-" + fixtures.suffix);
    }

    @Test
    void aCheckNeedsARule() {
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("Say hello", "Greet suppliers"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Greet suppliers of " + chef + " has no conditions of satisfaction to check");
    }

    @Test
    void aWindowMustEndAfterItStarts() {
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", NINE, SEVEN, chef, openingChecks()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the window must end after it starts: 09:00 to 07:00");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", NINE, NINE, chef, openingChecks()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNameIsUsedOnceAtASite() {
        checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, openingChecks());

        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, openingChecks()))
                .isInstanceOf(KitchenConflictException.class)
                .hasMessage("the site already has a checklist named Opening checks");
    }

    @Test
    void everyPartIsRequired() {
        List<NewCheck> nullCheck = new ArrayList<>();
        nullCheck.add(null);

        assertThatThrownBy(() -> checklists.create(null, "Opening checks", SEVEN, NINE, chef, openingChecks()))
                .hasMessage("site is required");
        assertThatThrownBy(() -> checklists.create(site.id(), " ", SEVEN, NINE, chef, openingChecks()))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("name is required");
        assertThatThrownBy(() -> checklists.create(site.id(), null, SEVEN, NINE, chef, openingChecks()))
                .hasMessage("name is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", null, NINE, chef, openingChecks()))
                .hasMessage("windowStart is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, null, chef, openingChecks()))
                .hasMessage("windowEnd is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, null, openingChecks()))
                .hasMessage("roleType is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, "Pilot", openingChecks()))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no role type Pilot");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, null))
                .hasMessage("a checklist needs at least one check");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, List.of()))
                .hasMessage("a checklist needs at least one check");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef, nullCheck))
                .hasMessage("checks[0] is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("", "Check fridge"))))
                .hasMessage("checks[0].label is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck(null, "Check fridge"))))
                .hasMessage("checks[0].label is required");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("Fridge", null))))
                .hasMessage("checks[0].responsibility is required");
    }

    @Test
    void textLongerThanItsColumnIsABadRequest() {
        String longName = "x".repeat(201);

        assertThatThrownBy(() -> checklists.create(site.id(), longName, SEVEN, NINE, chef, openingChecks()))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("name is longer than 200 characters");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, longName,
                openingChecks()))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("roleType is longer than 200 characters");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("x".repeat(501), "Check fridge"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("checks[0].label is longer than 500 characters");
        assertThatThrownBy(() -> checklists.create(site.id(), "Opening checks", SEVEN, NINE, chef,
                List.of(new NewCheck("Fridge", longName))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("checks[0].responsibility is longer than 200 characters");
        checklists.create(site.id(), "x".repeat(200), SEVEN, NINE, chef,
                List.of(new NewCheck("x".repeat(500), "Check fridge")));
    }

    @Test
    void anUnknownSiteOrChecklistIsNotFound() {
        assertThatThrownBy(() -> checklists.create("nowhere", "Opening checks", SEVEN, NINE, chef, openingChecks()))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no site nowhere");
        assertThatThrownBy(() -> checklists.view("nothing"))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no checklist nothing");
    }
}
