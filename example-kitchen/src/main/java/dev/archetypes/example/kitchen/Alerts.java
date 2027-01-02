package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.AlertEntity;
import dev.archetypes.example.kitchen.store.AlertRepository;
import dev.archetypes.example.kitchen.store.CheckEntity;
import dev.archetypes.example.kitchen.store.CheckResultEntity;
import dev.archetypes.example.kitchen.store.CheckResultRepository;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.ChecklistRepository;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.store.RunRepository;
import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.AlertView;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The kitchen's alerts: a run with a failed check raises a {@link #FAILED_CHECK} alert listing them, and a checklist
 * window that ended with no run raises a {@link #MISSED_WINDOW} alert. Missed windows are found by looking (reading
 * the overview, a site or the alerts), not by a timer. An alert stays open until someone resolves it with a note.
 * There is one alert per checklist, business date and kind; the unique key {@code uq_kitchen_alert} backs that.
 */
@Service
@Transactional
public class Alerts implements KitchenEvents {

    public static final String FAILED_CHECK = "FAILED_CHECK";
    public static final String MISSED_WINDOW = "MISSED_WINDOW";

    /** The longest note the table holds. */
    static final int NOTE_LENGTH = 2000;

    private static final Comparator<AlertEntity> OPEN_FIRST_THEN_NEWEST =
            Comparator.comparing((AlertEntity alert) -> alert.resolvedAt() != null)
                    .thenComparing(AlertEntity::businessDate, Comparator.reverseOrder())
                    .thenComparing(AlertEntity::raisedAt, Comparator.reverseOrder())
                    .thenComparing(AlertEntity::kind);

    private final KitchenDirectory directory;
    private final Checklists checklists;
    private final PartyManager parties;
    private final KitchenClock clock;
    private final AlertRepository alerts;
    private final ChecklistRepository checklistRows;
    private final RunRepository runs;
    private final CheckResultRepository results;
    private final TransactionTemplate separately;
    private final TransactionTemplate reading;

    Alerts(KitchenDirectory directory, Checklists checklists, PartyManager parties, KitchenClock clock,
            AlertRepository alerts, ChecklistRepository checklistRows, RunRepository runs,
            CheckResultRepository results, PlatformTransactionManager transactions) {
        this.directory = directory;
        this.checklists = checklists;
        this.parties = parties;
        this.clock = clock;
        this.alerts = alerts;
        this.checklistRows = checklistRows;
        this.runs = runs;
        this.results = results;
        this.separately = new TransactionTemplate(transactions);
        this.separately.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.reading = new TransactionTemplate(transactions);
        this.reading.setReadOnly(true);
    }

    /** A run was stored with a failed check: it raises the run's alert, in the recording's transaction. */
    @Override
    public void runFailed(RunEntity run) {
        raiseFailed(run);
    }

    /**
     * The run's {@link #FAILED_CHECK} alert, raised when the run was recorded, with a note listing the labels of its
     * failed checks in the checklist's order. Raising it again returns the one already raised. A checklist has one run
     * a business date ({@code uq_kitchen_run}), so two of these can't race for the same alert.
     */
    public AlertEntity raiseFailed(RunEntity run) {
        return alerts.findByRunId(run.id()).orElseGet(() -> {
            ChecklistEntity checklist = checklists.checklist(run.checklistId());
            String note = "Failed: " + String.join(", ", failedChecks(run.id(), checklist.id()));
            return alerts.save(new AlertEntity(UUID.randomUUID().toString(), checklist.siteId(), FAILED_CHECK,
                    checklist.id(), run.businessDate(), run.id(), run.recordedAt(), fitted(note)));
        });
    }

    /** Raises the site's missed windows up to now. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void raiseMissed(String siteId) {
        raiseMissed(siteId, clock.now());
    }

    /**
     * Raises a {@link #MISSED_WINDOW} alert for each of the site's checklists on each date from the day it was created
     * to {@code asOf}'s date at the site whose window had ended by {@code asOf} with no run, unless one was raised
     * already. So a late run recorded before anyone looks means no alert, and one recorded after leaves it open.
     *
     * <p>Looking twice raises nothing new. Two readers looking at once may both find no alert; each insert runs in a
     * transaction of its own, and the one that breaks {@code uq_kitchen_alert} counts the alert as already raised, so
     * the reader's request carries on, and its own transaction isn't spoilt by the failed insert. Because the insert
     * commits on its own, the checklist must already be committed: don't call this in a transaction that created it.
     *
     * <p>It runs outside any transaction, and a reader calls it before its own read, not inside it: an insert in a
     * transaction of its own, started while the reader's held a pooled connection, would take a second one, and
     * readers looking at once could starve the pool.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void raiseMissed(String siteId, Instant asOf) {
        // What's missing is found in a read-only transaction that ends, and gives its connection back, first.
        List<AlertEntity> missed = reading.execute(status -> missedWindows(directory.site(siteId), asOf));
        missed.forEach(this::insertMissed);
    }

    private List<AlertEntity> missedWindows(SiteEntity site, Instant asOf) {
        LocalDateTime local = LocalDateTime.ofInstant(asOf, ZoneId.of(site.timeZone()));
        List<AlertEntity> missed = new ArrayList<>();
        for (ChecklistEntity checklist : checklistRows.findBySiteIdOrderByName(site.id())) {
            Set<LocalDate> ran = runs.findByChecklistIdOrderByBusinessDateDesc(checklist.id()).stream()
                    .map(RunEntity::businessDate).collect(Collectors.toSet());
            Set<LocalDate> raised = alerts.findByChecklistIdAndKind(checklist.id(), MISSED_WINDOW).stream()
                    .map(AlertEntity::businessDate).collect(Collectors.toSet());
            LocalDate lastEnded = Runs.afterWindow(local.toLocalTime(), checklist)
                    ? local.toLocalDate()
                    : local.toLocalDate().minusDays(1);
            for (LocalDate date = checklist.createdOn(); !date.isAfter(lastEnded); date = date.plusDays(1)) {
                if (!ran.contains(date) && !raised.contains(date)) {
                    missed.add(new AlertEntity(UUID.randomUUID().toString(), checklist.siteId(), MISSED_WINDOW,
                            checklist.id(), date, null, asOf,
                            "No run of " + checklist.name() + " by " + checklist.windowEnd()));
                }
            }
        }
        return missed;
    }

    private void insertMissed(AlertEntity alert) {
        try {
            separately.executeWithoutResult(status -> alerts.saveAndFlush(alert));
        } catch (DataIntegrityViolationException e) {
            if (!UniqueKeys.breaks(e, "uq_kitchen_alert")) {
                throw e;
            }
            // Someone looking at the same time raised it first: it's raised, which is all this wanted.
        }
    }

    /**
     * Resolves the alert: {@code by} must be a known party and the note not blank; it replaces the note the alert was
     * raised with. An alert resolved already is a {@link KitchenConflictException}: a conditional update decides, so
     * of two racing resolutions one wins.
     */
    public AlertEntity resolve(String alertId, PartyIdentifier by, String note) {
        return resolve(alertId, by, note, clock.now());
    }

    /** As {@link #resolve(String, PartyIdentifier, String)}, resolved as of {@code at} (the demo's past week). */
    public AlertEntity resolve(String alertId, PartyIdentifier by, String note, Instant at) {
        alert(alertId);
        party(Requests.required(by, "party"));
        if (note == null || note.isBlank()) {
            throw new IllegalArgumentException("note is required");
        }
        if (note.length() > NOTE_LENGTH) {
            throw new IllegalArgumentException("note is longer than " + NOTE_LENGTH + " characters");
        }
        if (alerts.resolve(alertId, by.identifier(), at, note) == 0) {
            throw new KitchenConflictException("alert " + alertId + " is already resolved");
        }
        return alert(alertId);
    }

    /**
     * The alerts of a site (or every site, if null), open or resolved only if {@code open} says which: open first,
     * then the newest business date first. Looking raises the missed windows first, before the read's transaction.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<AlertView> list(String siteId, Boolean open) {
        List<SiteEntity> sites = siteId == null ? directory.sites() : List.of(directory.site(siteId));
        sites.forEach(site -> raiseMissed(site.id()));
        return reading.execute(status -> {
            List<AlertEntity> found = siteId == null ? alerts.findAll() : alerts.findBySiteId(siteId);
            Map<String, SiteEntity> byId = sites.stream()
                    .collect(Collectors.toMap(SiteEntity::id, Function.identity()));
            return found.stream()
                    .filter(alert -> open == null || open == (alert.resolvedAt() == null))
                    .sorted(OPEN_FIRST_THEN_NEWEST)
                    .map(alert -> view(alert, byId.get(alert.siteId())))
                    .toList();
        });
    }

    /** How many of the site's alerts are open. */
    @Transactional(readOnly = true)
    public long openCount(String siteId) {
        return alerts.countBySiteIdAndResolvedAtIsNull(siteId);
    }

    @Transactional(readOnly = true)
    public AlertView view(String alertId) {
        AlertEntity alert = alert(alertId);
        return view(alert, directory.site(alert.siteId()));
    }

    /** The alert with this id; an unknown one is a {@link NoSuchElementException}. */
    @Transactional(readOnly = true)
    public AlertEntity alert(String alertId) {
        return alerts.findById(alertId).orElseThrow(() -> new NoSuchElementException("no alert " + alertId));
    }

    private AlertView view(AlertEntity alert, SiteEntity site) {
        ChecklistEntity checklist = checklists.checklist(alert.checklistId());
        List<String> failed = alert.runId() == null ? List.of() : failedChecks(alert.runId(), checklist.id());
        return new AlertView(alert.id(), site.id(), nameOf(site.partyId()), alert.kind(), checklist.id(),
                checklist.name(), alert.businessDate(), alert.runId(), failed, alert.raisedAt(),
                alert.resolvedAt() == null, alert.resolvedAt(), alert.resolvedBy(), nameOf(alert.resolvedBy()),
                alert.note());
    }

    /** The labels of the run's failed checks, in the checklist's order, from the results stored when it was run. */
    private List<String> failedChecks(String runId, String checklistId) {
        Set<String> failed = results.findByRunId(runId).stream()
                .filter(result -> !result.passed())
                .map(CheckResultEntity::checkId)
                .collect(Collectors.toSet());
        return checklists.checks(checklistId).stream()
                .filter(check -> failed.contains(check.id()))
                .map(CheckEntity::label)
                .toList();
    }

    /** The note, cut to fit its column if a run failed very many long-labelled checks. */
    private static String fitted(String note) {
        return note.length() <= NOTE_LENGTH ? note : note.substring(0, NOTE_LENGTH - 3) + "...";
    }

    private Party party(PartyIdentifier id) {
        return parties.findPartyByPartyIdentifier(id)
                .orElseThrow(() -> new IllegalArgumentException("no party " + id.identifier()));
    }

    private String nameOf(String partyId) {
        return partyId == null ? null : party(new PartyIdentifier(partyId)).name();
    }
}
