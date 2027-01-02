package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.ChecklistRepository;
import dev.archetypes.example.kitchen.store.CheckResultRepository;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.store.RunRepository;
import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.OverviewView;
import dev.archetypes.example.kitchen.web.OverviewView.ChecklistStatus;
import dev.archetypes.example.kitchen.web.OverviewView.SiteOverview;
import dev.archetypes.example.kitchen.web.ReadingPoint;
import dev.archetypes.example.kitchen.web.SiteSummaryView;
import dev.archetypes.example.persistence.rule.RuleContextJson;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Oversight across sites: each site's checklists today with their status, its open alerts, and one reading over time.
 * A status comes from the stored run and its stored check results, never from assessing anything again.
 */
@Service
@Transactional
public class Overview {

    /** How many days of readings, today included, a query with no dates gives. */
    static final int DEFAULT_DAYS = 30;

    private final KitchenDirectory directory;
    private final Alerts alerts;
    private final KitchenClock clock;
    private final ChecklistRepository checklists;
    private final RunRepository runs;
    private final CheckResultRepository results;
    private final TransactionTemplate reading;

    Overview(KitchenDirectory directory, Alerts alerts, KitchenClock clock, ChecklistRepository checklists,
            RunRepository runs, CheckResultRepository results, PlatformTransactionManager transactions) {
        this.directory = directory;
        this.alerts = alerts;
        this.clock = clock;
        this.checklists = checklists;
        this.runs = runs;
        this.results = results;
        this.reading = new TransactionTemplate(transactions);
        this.reading.setReadOnly(true);
    }

    /**
     * Every site by name, each with today's checklists (today in the site's time zone) and its open alert count.
     * Looking raises the missed windows first, so reading it is a write, but reading it twice changes nothing. They are
     * raised before the read's transaction starts, not inside it (see {@link Alerts#raiseMissed(String, Instant)}).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OverviewView overview() {
        Instant now = clock.now();
        List<SiteEntity> sites = directory.sites();
        sites.forEach(site -> alerts.raiseMissed(site.id(), now));
        return reading.execute(status -> new OverviewView(sites.stream()
                .map(site -> site(site, now))
                .sorted(Comparator.comparing(SiteOverview::name))
                .toList()));
    }

    private SiteOverview site(SiteEntity site, Instant now) {
        ZoneId zone = ZoneId.of(site.timeZone());
        LocalDateTime local = LocalDateTime.ofInstant(now, zone);
        SiteSummaryView summary = directory.summary(site);
        List<ChecklistStatus> statuses = checklists.findBySiteIdOrderByName(site.id()).stream()
                .map(checklist -> status(checklist, zone, local))
                .toList();
        return new SiteOverview(site.id(), site.partyId(), summary.name(), site.timeZone(), local.toLocalDate(),
                alerts.openCount(site.id()), statuses);
    }

    /**
     * The checklist's status on {@code local}'s date: with no run, {@code due} until the window ends and
     * {@code missed} after; a run recorded after the window ended is {@code late}, passing or not ({@code
     * lateAndFailed} says which); otherwise {@code failed} if a check failed and {@code done} if none did.
     */
    private ChecklistStatus status(ChecklistEntity checklist, ZoneId zone, LocalDateTime local) {
        Optional<RunEntity> today = runs.findByChecklistIdAndBusinessDate(checklist.id(), local.toLocalDate());
        if (today.isEmpty()) {
            String status = Runs.afterWindow(local.toLocalTime(), checklist) ? "missed" : "due";
            return new ChecklistStatus(checklist.id(), checklist.name(), checklist.windowStart(),
                    checklist.windowEnd(), status, false, null);
        }
        RunEntity run = today.get();
        boolean failed = results.findByRunId(run.id()).stream().anyMatch(result -> !result.passed());
        boolean late = Runs.afterWindow(LocalTime.ofInstant(run.recordedAt(), zone), checklist);
        String status = late ? "late" : failed ? "failed" : "done";
        return new ChecklistStatus(checklist.id(), checklist.name(), checklist.windowStart(), checklist.windowEnd(),
                status, late && failed, run.id());
    }

    /**
     * One point per run of the site's checklists that recorded {@code variable} as a number, oldest first. Without
     * {@code to} it's today at the site; without {@code from} it's the {@value #DEFAULT_DAYS} days up to {@code to}.
     */
    @Transactional(readOnly = true)
    public List<ReadingPoint> readings(String siteId, String variable, LocalDate from, LocalDate to) {
        SiteEntity site = directory.site(siteId);
        LocalDate end = to != null ? to : clock.today(ZoneId.of(site.timeZone()));
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("from " + start + " is after to " + end);
        }
        return runs.findBySiteBetween(site.id(), start, end).stream()
                .<ReadingPoint>mapMulti((run, points) -> {
                    // A run without the reading, or with it as true or false, has no point to plot.
                    if (Readings.values(RuleContextJson.fromJson(run.readings())).get(variable)
                            instanceof BigDecimal value) {
                        points.accept(new ReadingPoint(run.businessDate(), value));
                    }
                })
                .toList();
    }
}
