package dev.archetypes.example.kitchen;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.kitchen.store.AlertEntity;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

/**
 * Seeds the kitchen demo (the spec's "Demo data") on start, under its own property, so a fresh app has something to
 * show: Harbour Kitchens Ltd's Harbour Café and Central Kitchen, four staff, opening and closing checks at each, and
 * the seven days up to yesterday by the clock, so the demo always looks current.
 *
 * <p>Everything goes through the kitchen's services, one transaction each, never straight to the tables: every past
 * result is the library's assessment of the readings, and every alert was raised by {@link Alerts}. The sites and
 * checklists are committed before missed windows are raised, as {@link Alerts#raiseMissed(String, Instant)} needs.
 * The week has one failed freezer reading whose alert stays open, one failed closing run whose alert Morgan resolved,
 * and one missed opening window. Morgan signed off every run but yesterday's, the morning after.
 *
 * <p>It seeds nothing if the app already has a site, so a database that outlives the app isn't seeded twice.
 *
 * <p>It seeds while the context starts, in a lifecycle phase just before the web server's, so the port opens only
 * once the demo is complete. Looking raises missed-window alerts, so a look at a half-written week would raise one
 * for every day whose runs weren't written yet (#180); a {@code CommandLineRunner} runs after the port is open.
 */
@Component
@ConditionalOnProperty(name = KitchenRunner.ENABLED, havingValue = "true")
public class KitchenRunner implements SmartLifecycle {

    public static final String ENABLED = "archetypes.kitchen-demo.enabled";

    static final ZoneId ZONE = ZoneId.of("Europe/London");
    static final int DAYS = 7;
    static final String OPENING = "Opening checks";
    static final String CLOSING = "Closing checks";

    /** Just before the web server starts, so nobody can look at the kitchen until the demo is seeded. */
    static final int PHASE = WebServerApplicationContext.START_STOP_LIFECYCLE_PHASE - 1;

    private static final LocalTime OPENS = LocalTime.of(7, 0);
    private static final LocalTime OPENING_ENDS = LocalTime.of(9, 0);
    private static final LocalTime CLOSES = LocalTime.of(21, 0);
    private static final LocalTime CLOSING_ENDS = LocalTime.of(23, 0);

    private static final List<NewCheck> OPENING_CHECKS = List.of(
            new NewCheck("Fridge at or below 5C", KitchenRoleTypes.CHECK_FRIDGE),
            new NewCheck("Freezer at or below -18C", KitchenRoleTypes.CHECK_FREEZER),
            new NewCheck("Hand-wash station stocked", KitchenRoleTypes.CHECK_HAND_WASH));
    private static final List<NewCheck> CLOSING_CHECKS = List.of(
            new NewCheck("Fridge at or below 5C", KitchenRoleTypes.CHECK_FRIDGE),
            new NewCheck("Surfaces sanitised", KitchenRoleTypes.CHECK_SURFACES),
            new NewCheck("Bins emptied", KitchenRoleTypes.CHECK_BINS));

    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    private final KitchenDirectory directory;
    private final Checklists checklists;
    private final Runs runs;
    private final Alerts alerts;
    private final KitchenClock clock;
    private volatile boolean running;

    KitchenRunner(PartyManager parties, PartyRelationshipManager manager, KitchenDirectory directory,
            Checklists checklists, Runs runs, Alerts alerts, KitchenClock clock) {
        this.parties = parties;
        this.manager = manager;
        this.directory = directory;
        this.checklists = checklists;
        this.runs = runs;
        this.alerts = alerts;
        this.clock = clock;
    }

    @Override
    public void start() {
        seed();
        running = true;
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return PHASE;
    }

    void seed() {
        if (!directory.sites().isEmpty()) {
            return;
        }
        // The role types are the kitchen's migrations' (db/kitchen V2), found by name.
        PartyRoleType openingChef = directory.roleType(KitchenRoleTypes.OPENING_CHEF_NAME);
        PartyRoleType closingChef = directory.roleType(KitchenRoleTypes.CLOSING_CHEF_NAME);
        PartyRoleType kitchenManager = directory.roleType(KitchenRoleTypes.KITCHEN_MANAGER_NAME);

        PartyIdentifier business = organization("Harbour Kitchens Ltd");
        String cafe = directory.addSite(business, organization("Harbour Café"), ZONE).id();
        String central = directory.addSite(business, organization("Central Kitchen"), ZONE).id();

        PartyIdentifier sam = person("Sam", "Okafor");
        PartyIdentifier priya = person("Priya", "Shah");
        PartyIdentifier morgan = person("Morgan", "Lee");
        PartyIdentifier jo = person("Jo", "Reed");
        for (String site : List.of(cafe, central)) {
            directory.employ(site, sam);
            directory.employ(site, priya);
            directory.employ(site, morgan);
        }
        directory.employ(cafe, jo);
        manager.assignRole(sam, openingChef);
        manager.assignRole(priya, closingChef);
        manager.assignRole(jo, openingChef);
        // The sign-off responsibility needs its requirement met, so Morgan's level is recorded first.
        foodSafetyLevel(morgan, 3);
        foodSafetyLevel(jo, 1);
        PartyRole managerRole = manager.assignRole(morgan, kitchenManager);
        manager.assignResponsibility(managerRole.id(), KitchenRoleTypes.SIGN_OFF, ValidityPeriod.ALWAYS, null);

        LocalDate today = clock.today(ZONE);
        LocalDate firstDay = today.minusDays(DAYS);
        String cafeOpening = checklist(cafe, OPENING, OPENS, OPENING_ENDS, KitchenRoleTypes.OPENING_CHEF_NAME,
                OPENING_CHECKS, firstDay);
        String cafeClosing = checklist(cafe, CLOSING, CLOSES, CLOSING_ENDS, KitchenRoleTypes.CLOSING_CHEF_NAME,
                CLOSING_CHECKS, firstDay);
        String centralOpening = checklist(central, OPENING, OPENS, OPENING_ENDS, KitchenRoleTypes.OPENING_CHEF_NAME,
                OPENING_CHECKS, firstDay);
        String centralClosing = checklist(central, CLOSING, CLOSES, CLOSING_ENDS, KitchenRoleTypes.CLOSING_CHEF_NAME,
                CLOSING_CHECKS, firstDay);

        List<RunEntity> week = new ArrayList<>();
        for (int daysAgo = DAYS; daysAgo >= 1; daysAgo--) {
            LocalDate day = today.minusDays(daysAgo);
            // Jo, the trainee, opens the café now and then; Sam opens it otherwise, and Central Kitchen every day.
            PartyIdentifier cafeOpener = daysAgo % 3 == 0 ? jo : sam;
            int freezer = daysAgo == 4 ? -12 : -22 + daysAgo % 4;
            week.add(runs.record(cafeOpening, cafeOpener, opening(2 + daysAgo % 3, freezer), at(day, 7, 20)));
            if (daysAgo != 2) {
                week.add(runs.record(centralOpening, sam,
                        opening(3 + daysAgo % 2, -21 + daysAgo % 3), at(day, 7, 45)));
            }
            week.add(runs.record(cafeClosing, priya, closing(3 + daysAgo % 2), at(day, 21, 30)));
            RunEntity centralClose = runs.record(centralClosing, priya, closing(daysAgo == 3 ? 9 : 4),
                    at(day, 22, 10));
            week.add(centralClose);
            if (daysAgo == 3) {
                AlertEntity warmFridge = alerts.raiseFailed(centralClose);
                alerts.resolve(warmFridge.id(), morgan, "door seal replaced", at(day.plusDays(1), 9, 30));
            }
        }
        // Morgan reviews each day's runs the next morning; yesterday's are still waiting.
        LocalDate yesterday = today.minusDays(1);
        week.stream()
                .filter(run -> run.businessDate().isBefore(yesterday))
                .forEach(run -> runs.signOff(run.id(), morgan, at(run.businessDate().plusDays(1), 10, 0)));
        // Central Kitchen's opening two days ago was missed: noticed when someone looked that morning.
        alerts.raiseMissed(central, at(today.minusDays(2), 9, 30));
    }

    private String checklist(String site, String name, LocalTime start, LocalTime end, String roleType,
            List<NewCheck> checks, LocalDate createdOn) {
        return checklists.create(site, name, start, end, roleType, checks, createdOn).id();
    }

    private PartyIdentifier organization(String name) {
        PartyIdentifier id = PartyIdentifier.random();
        parties.addParty(Organization.of(id, OrganizationName.of(name)));
        return id;
    }

    private PartyIdentifier person(String givenName, String familyName) {
        PartyIdentifier id = PartyIdentifier.random();
        parties.addParty(Person.of(id, PersonName.of(givenName, familyName)));
        return id;
    }

    private void foodSafetyLevel(PartyIdentifier person, int level) {
        manager.recordCapabilities(new Capabilities(person,
                RuleContext.named("food safety training").withVariable("foodSafetyLevel", BigDecimal.valueOf(level))));
    }

    private static Map<String, JsonNode> opening(int fridge, int freezer) {
        Map<String, JsonNode> readings = new LinkedHashMap<>();
        readings.put("fridgeTemp", JsonNodeFactory.instance.numberNode(fridge));
        readings.put("freezerTemp", JsonNodeFactory.instance.numberNode(freezer));
        readings.put("handWashStocked", JsonNodeFactory.instance.booleanNode(true));
        return readings;
    }

    private static Map<String, JsonNode> closing(int fridge) {
        Map<String, JsonNode> readings = new LinkedHashMap<>();
        readings.put("fridgeTemp", JsonNodeFactory.instance.numberNode(fridge));
        readings.put("surfacesSanitised", JsonNodeFactory.instance.booleanNode(true));
        readings.put("binsEmptied", JsonNodeFactory.instance.booleanNode(true));
        return readings;
    }

    private static Instant at(LocalDate day, int hour, int minute) {
        return day.atTime(hour, minute).atZone(ZONE).toInstant();
    }
}
