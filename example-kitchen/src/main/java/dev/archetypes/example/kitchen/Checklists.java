package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.CheckEntity;
import dev.archetypes.example.kitchen.store.CheckRepository;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.ChecklistRepository;
import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.ChecklistView;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A site's checklists (Call 2): a daily window, the role type whose staff run it, and its checks in order. Each check
 * is a responsibility of that role type, and its rule is the responsibility's conditions of satisfaction, which stay
 * with the role type in the shared store. A checklist picks from what the role type has; it can't add to it.
 */
@Service
@Transactional
public class Checklists {

    /** The longest checklist name, role type or responsibility name, and check label the tables hold. */
    static final int NAME_LENGTH = 200;
    static final int LABEL_LENGTH = 500;

    private final KitchenDirectory directory;
    private final PartyRelationshipManager manager;
    private final KitchenClock clock;
    private final ChecklistRepository checklists;
    private final CheckRepository checks;

    Checklists(KitchenDirectory directory, PartyRelationshipManager manager, KitchenClock clock,
            ChecklistRepository checklists, CheckRepository checks) {
        this.directory = directory;
        this.manager = manager;
        this.clock = clock;
        this.checklists = checklists;
        this.checks = checks;
    }

    /**
     * A new checklist at the site, created today in the site's time zone. Every check must name a mandatory
     * responsibility of {@code roleType} that has conditions of satisfaction, and the window must end after it
     * starts. A name the site already uses is a {@link KitchenConflictException}.
     */
    public ChecklistEntity create(String siteId, String name, LocalTime windowStart, LocalTime windowEnd,
            String roleType, List<NewCheck> newChecks) {
        return create(siteId, name, windowStart, windowEnd, roleType, newChecks, null);
    }

    /**
     * As {@link #create(String, String, LocalTime, LocalTime, String, List)}, but created on {@code createdOn} (today
     * at the site if null): the demo's checklists date from the start of its past week, so a window missed then can be
     * raised.
     */
    public ChecklistEntity create(String siteId, String name, LocalTime windowStart, LocalTime windowEnd,
            String roleType, List<NewCheck> newChecks, LocalDate createdOn) {
        SiteEntity site = directory.site(Requests.required(siteId, "site"));
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        fits(name, NAME_LENGTH, "name");
        Requests.required(windowStart, "windowStart");
        Requests.required(windowEnd, "windowEnd");
        if (!windowStart.isBefore(windowEnd)) {
            throw new IllegalArgumentException("the window must end after it starts: " + windowStart + " to "
                    + windowEnd);
        }
        fits(Requests.required(roleType, "roleType"), NAME_LENGTH, "roleType");
        PartyRoleType type = manager.findRoleType(roleType)
                .orElseThrow(() -> new IllegalArgumentException("no role type " + roleType));
        if (newChecks == null || newChecks.isEmpty()) {
            throw new IllegalArgumentException("a checklist needs at least one check");
        }
        for (int i = 0; i < newChecks.size(); i++) {
            requireCheck(type, newChecks.get(i), "checks[" + i + "]");
        }
        // The unique key decides a duplicate name, so two requests racing for one name can't both win.
        ChecklistEntity checklist;
        try {
            checklist = checklists.saveAndFlush(new ChecklistEntity(UUID.randomUUID().toString(), site.id(), name,
                    windowStart, windowEnd, type.name(),
                    createdOn != null ? createdOn : clock.today(ZoneId.of(site.timeZone()))));
        } catch (DataIntegrityViolationException e) {
            throw UniqueKeys.conflictIf(e, "uq_kitchen_checklist",
                    () -> new KitchenConflictException("the site already has a checklist named " + name));
        }
        for (int i = 0; i < newChecks.size(); i++) {
            NewCheck check = newChecks.get(i);
            checks.save(new CheckEntity(UUID.randomUUID().toString(), checklist.id(), i + 1, check.label(),
                    check.responsibility()));
        }
        return checklist;
    }

    /** The checklist with this id; an unknown one is a {@link NoSuchElementException}. */
    @Transactional(readOnly = true)
    public ChecklistEntity checklist(String checklistId) {
        return checklists.findById(checklistId)
                .orElseThrow(() -> new NoSuchElementException("no checklist " + checklistId));
    }

    /** Its checks, in order. */
    @Transactional(readOnly = true)
    public List<CheckEntity> checks(String checklistId) {
        return checks.findByChecklistIdOrderByPosition(checklistId);
    }

    /** The checklist with each check's rule. */
    @Transactional(readOnly = true)
    public ChecklistView view(String checklistId) {
        return view(checklist(checklistId));
    }

    /** The site's checklists by name, each with its checks' rules. */
    @Transactional(readOnly = true)
    public List<ChecklistView> ofSite(String siteId) {
        return checklists.findBySiteIdOrderByName(siteId).stream().map(this::view).toList();
    }

    private ChecklistView view(ChecklistEntity checklist) {
        PartyRoleType type = manager.findRoleType(checklist.roleType()).orElseThrow();
        return ChecklistView.of(checklist, checks(checklist.id()),
                responsibility -> type.findResponsibility(responsibility).orElseThrow());
    }

    /** {@code value}, if it fits its column; a longer one is the client's mistake, not the database's. */
    private static String fits(String value, int length, String field) {
        if (value.length() > length) {
            throw new IllegalArgumentException(field + " is longer than " + length + " characters");
        }
        return value;
    }

    private static void requireCheck(PartyRoleType type, NewCheck check, String field) {
        Requests.required(check, field);
        if (check.label() == null || check.label().isBlank()) {
            throw new IllegalArgumentException(field + ".label is required");
        }
        fits(check.label(), LABEL_LENGTH, field + ".label");
        String name = fits(Requests.required(check.responsibility(), field + ".responsibility"), NAME_LENGTH,
                field + ".responsibility");
        Responsibility responsibility = type.findResponsibility(name)
                .orElseThrow(() -> new IllegalArgumentException(type.name() + " has no responsibility " + name));
        if (!type.isMandatory(name)) {
            throw new IllegalArgumentException(name + " is an optional responsibility of " + type.name()
                    + "; a check must be a mandatory one");
        }
        if (responsibility.conditionsOfSatisfaction() == null) {
            throw new IllegalArgumentException(name + " of " + type.name()
                    + " has no conditions of satisfaction to check");
        }
    }
}
