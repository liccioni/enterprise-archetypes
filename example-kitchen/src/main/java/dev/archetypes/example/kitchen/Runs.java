package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.CheckEntity;
import dev.archetypes.example.kitchen.store.CheckResultEntity;
import dev.archetypes.example.kitchen.store.CheckResultRepository;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.store.RunRepository;
import dev.archetypes.example.kitchen.web.CheckResultView;
import dev.archetypes.example.kitchen.web.RunView;
import dev.archetypes.example.persistence.rule.RuleContextJson;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.persistence.web.RuleEvaluation;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.Literal;
import dev.archetypes.rule.MissingFactException;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import dev.archetypes.rule.RuleSetExplanation;
import dev.archetypes.rule.RuleSetExplanation.RuleOutcome;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Checklist runs: a member of staff records the day's readings, each check's conditions of satisfaction are assessed
 * against them by the library, and a kitchen manager signs the run off. A run's business date is the day it was
 * recorded in the site's time zone; a checklist has one run a business date.
 */
@Service
@Transactional
public class Runs {

    private final Checklists checklists;
    private final KitchenDirectory directory;
    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    private final KitchenClock clock;
    private final KitchenEvents events;
    private final RunRepository runs;
    private final CheckResultRepository results;

    Runs(Checklists checklists, KitchenDirectory directory, PartyManager parties, PartyRelationshipManager manager,
            KitchenClock clock, KitchenEvents events, RunRepository runs, CheckResultRepository results) {
        this.checklists = checklists;
        this.directory = directory;
        this.parties = parties;
        this.manager = manager;
        this.clock = clock;
        this.events = events;
        this.runs = runs;
        this.results = results;
    }

    /** Records today's run of the checklist, now. */
    public RunEntity record(String checklistId, PartyIdentifier recorder, Map<String, JsonNode> readings) {
        return record(checklistId, recorder, readings, clock.now());
    }

    /**
     * Records the checklist's run as of {@code at}: its business date is {@code at}'s date at the site, so this is
     * how a run for an earlier day (the demo's past week) is written. The recorder must work at the site and hold the
     * checklist's role type. Every check is assessed; a reading a check needs but lacks fails that check. A second
     * run for the same business date is a {@link KitchenConflictException}.
     */
    public RunEntity record(String checklistId, PartyIdentifier recorder, Map<String, JsonNode> readings,
            Instant at) {
        ChecklistEntity checklist = checklists.checklist(checklistId);
        Requests.required(recorder, "recordedBy");
        if (!directory.worksAt(checklist.siteId(), recorder)) {
            throw new IllegalArgumentException(recorder.identifier() + " doesn't work at the checklist's site");
        }
        if (!directory.holdsRoleType(recorder, checklist.roleType())) {
            throw new IllegalArgumentException(recorder.identifier() + " doesn't hold the role type "
                    + checklist.roleType() + " that runs " + checklist.name());
        }
        RuleContext context = Readings.context(checklist.name(), readings);
        LocalDate businessDate = LocalDate.ofInstant(at, zoneOf(checklist));
        // The unique key decides a second run for the date, so two chefs racing to record can't both win.
        RunEntity run;
        try {
            run = runs.saveAndFlush(new RunEntity(UUID.randomUUID().toString(), checklist.id(), businessDate,
                    recorder.identifier(), at, RuleContextJson.toJson(context)));
        } catch (DataIntegrityViolationException e) {
            throw UniqueKeys.conflictIf(e, "uq_kitchen_run", () -> new KitchenConflictException(
                    checklist.name() + " already has a run on " + businessDate));
        }
        PartyRoleType type = manager.findRoleType(checklist.roleType()).orElseThrow();
        boolean failed = false;
        for (CheckEntity check : checklists.checks(checklist.id())) {
            CheckResultEntity result = assess(run, check,
                    type.findResponsibility(check.responsibility()).orElseThrow(), context);
            results.save(result);
            failed |= !result.passed();
        }
        if (failed) {
            events.runFailed(run);
        }
        return run;
    }

    /** Signs the run off, now. */
    public RunEntity signOff(String runId, PartyIdentifier signer) {
        return signOff(runId, signer, clock.now());
    }

    /**
     * Signs the run off as of {@code at} (the demo's past week), checking in this order: {@code signer} meets the
     * requirements of the seeded {@code Kitchen manager} type's {@link KitchenRoleTypes#SIGN_OFF} by their
     * capabilities (a
     * {@link RequirementNotMetException} with the library's explanation if not); they hold a role carrying it,
     * optional responsibilities included; and no one has signed the run off yet (a {@link KitchenConflictException}).
     * A run with failed checks may be signed off: the manager has reviewed it.
     */
    public RunEntity signOff(String runId, PartyIdentifier signer, Instant at) {
        run(runId);
        Requests.required(signer, "party");
        party(signer);
        // Every kitchen app has the manager's type, seeded by its migrations, and the store refuses any other.
        requireMet(signer, signOffRequirements());
        boolean carries = manager.rolesOf(signer).stream()
                .flatMap(role -> manager.responsibilitiesOf(role.id()).stream())
                .anyMatch(assigned -> assigned.name().equals(KitchenRoleTypes.SIGN_OFF));
        if (!carries) {
            throw new IllegalArgumentException(signer.identifier() + " holds no role with the responsibility "
                    + KitchenRoleTypes.SIGN_OFF);
        }
        // A conditional update, not a read-then-write: the database decides which of two racing sign-offs wins.
        if (runs.signOff(runId, signer.identifier(), at) == 0) {
            throw new KitchenConflictException("run " + runId + " is already signed off");
        }
        return run(runId);
    }

    /** The run with this id; an unknown one is a {@link NoSuchElementException}. */
    @Transactional(readOnly = true)
    public RunEntity run(String runId) {
        return runs.findById(runId).orElseThrow(() -> new NoSuchElementException("no run " + runId));
    }

    /** The run with each check's result, in the checklist's order. */
    @Transactional(readOnly = true)
    public RunView view(String runId) {
        RunEntity run = run(runId);
        ChecklistEntity checklist = checklists.checklist(run.checklistId());
        Map<String, CheckResultEntity> byCheck = results.findByRunId(run.id()).stream()
                .collect(Collectors.toMap(CheckResultEntity::checkId, Function.identity()));
        List<CheckResultView> checks = checklists.checks(checklist.id()).stream().map(check -> {
            CheckResultEntity result = byCheck.get(check.id());
            return new CheckResultView(check.id(), check.position(), check.label(), check.responsibility(),
                    result.passed(), Json.read(result.explanation()));
        }).toList();
        return new RunView(run.id(), run.checklistId(), run.businessDate(), run.recordedBy(),
                nameOf(run.recordedBy()), run.recordedAt(), late(run, checklist),
                Readings.values(RuleContextJson.fromJson(run.readings())), run.signedOffBy(),
                nameOf(run.signedOffBy()), run.signedOffAt(), checks);
    }

    /** The checklist's runs, newest business date first. */
    @Transactional(readOnly = true)
    public List<RunView> ofChecklist(String checklistId) {
        checklists.checklist(checklistId);
        return runs.findByChecklistIdOrderByBusinessDateDesc(checklistId).stream()
                .map(run -> view(run.id()))
                .toList();
    }

    /** Whether the run was recorded after its checklist's window ended, by the site's clock. */
    private boolean late(RunEntity run, ChecklistEntity checklist) {
        return afterWindow(LocalTime.ofInstant(run.recordedAt(), zoneOf(checklist)), checklist);
    }

    /**
     * Whether {@code time}, at the site, is after the checklist's window ended: a run recorded then is late, and a
     * day that reaches it with no run has missed the window. At the end time itself the window is still open.
     */
    static boolean afterWindow(LocalTime time, ChecklistEntity checklist) {
        return time.isAfter(checklist.windowEnd());
    }

    private ZoneId zoneOf(ChecklistEntity checklist) {
        return ZoneId.of(directory.site(checklist.siteId()).timeZone());
    }

    /**
     * The check's result: the library's assessment of its responsibility's conditions against the readings. A
     * reading the conditions name but the run lacks fails the check, saying which.
     */
    private static CheckResultEntity assess(RunEntity run, CheckEntity check, Responsibility responsibility,
            RuleContext readings) {
        boolean passed;
        ObjectNode explanation;
        try {
            RuleSetExplanation explained = responsibility.conditionsOfSatisfaction().explain(readings);
            passed = explained.result().value();
            explanation = RuleEvaluation.of(explained);
        } catch (MissingFactException e) {
            passed = false;
            explanation = missing(e);
        }
        return new CheckResultEntity(UUID.randomUUID().toString(), run.id(), check.id(), passed,
                Json.write(explanation));
    }

    /** The sign-off responsibility's requirements, as the seeded {@code Kitchen manager} type has them. */
    private RuleSet signOffRequirements() {
        PartyRoleType kitchenManager = directory.roleType(KitchenRoleTypes.KITCHEN_MANAGER_NAME);
        return kitchenManager.findResponsibility(KitchenRoleTypes.SIGN_OFF)
                .orElseThrow(() -> new IllegalStateException(kitchenManager.name() + " has no responsibility "
                        + KitchenRoleTypes.SIGN_OFF))
                .requirementsForResponsibility();
    }

    private void requireMet(PartyIdentifier signer, RuleSet requirements) {
        RuleSetExplanation explained;
        try {
            explained = requirements.explain(manager.capabilitiesOf(signer).facts());
        } catch (MissingFactException e) {
            throw new RequirementNotMetException(signer.identifier() + " has no " + e.factName()
                    + " among their capabilities, which " + KitchenRoleTypes.SIGN_OFF + " requires", missing(e));
        }
        if (!explained.result().value()) {
            throw new RequirementNotMetException(signer.identifier() + " doesn't meet the requirements to "
                    + KitchenRoleTypes.SIGN_OFF + ": " + failedRules(explained), RuleEvaluation.of(explained));
        }
    }

    /** Each failed rule with the facts it read, e.g. {@code food safety trained (foodSafetyLevel)}. */
    static String failedRules(RuleSetExplanation explained) {
        return explained.outcomes().stream()
                .filter(outcome -> !outcome.value())
                .map(outcome -> outcome.ruleName() + " (" + factsRead(outcome) + ")")
                .collect(Collectors.joining(", "));
    }

    private static String factsRead(RuleOutcome outcome) {
        // An overridden rule wasn't evaluated, so it read no facts.
        return Stream.ofNullable(outcome.explanation())
                .flatMap(explanation -> explanation.steps().stream())
                .filter(step -> !(step.term() instanceof Operator) && !(step.term() instanceof Literal))
                .map(step -> step.value().name())
                .collect(Collectors.joining(", "));
    }

    private static ObjectNode missing(MissingFactException e) {
        ObjectNode node = Json.object();
        node.put("missing", e.factName());
        node.put("message", e.getMessage());
        return node;
    }

    private Party party(PartyIdentifier id) {
        return parties.findPartyByPartyIdentifier(id)
                .orElseThrow(() -> new IllegalArgumentException("no party " + id.identifier()));
    }

    private String nameOf(String partyId) {
        return partyId == null ? null : party(new PartyIdentifier(partyId)).name();
    }
}
