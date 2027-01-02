package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.store.SiteRepository;
import dev.archetypes.example.kitchen.web.SiteSummaryView;
import dev.archetypes.example.kitchen.web.StaffView;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who the kitchen is, as roles and relationships in the shared store (Call 1): a business plays {@code Kitchen
 * business}, each site's organization plays {@code Kitchen site} and is {@code Site of} the business, and a person
 * employed at a site plays {@code Kitchen staff} and {@code Works at} the site. The kitchen keeps only the site row
 * (its party, business and time zone); everything about parties and roles goes through the managers.
 */
@Service
@Transactional
public class KitchenDirectory {

    public static final String KITCHEN_BUSINESS = "Kitchen business";
    public static final String KITCHEN_SITE = "Kitchen site";
    public static final String KITCHEN_STAFF = "Kitchen staff";
    public static final String SITE_OF = "Site of";
    public static final String WORKS_AT = "Works at";

    static final PartyRoleType BUSINESS_TYPE = new PartyRoleType(KITCHEN_BUSINESS, "runs kitchen sites",
            Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    static final PartyRoleType SITE_TYPE = new PartyRoleType(KITCHEN_SITE,
            "a kitchen whose staff run checklists", Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    static final PartyRoleType STAFF_TYPE = new PartyRoleType(KITCHEN_STAFF, "works in a kitchen",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
    static final PartyRelationshipType SITE_OF_TYPE = new PartyRelationshipType(SITE_OF,
            "a business runs a kitchen site",
            Set.of(new PartyRelationshipConstraint(KITCHEN_BUSINESS, KITCHEN_SITE)));
    static final PartyRelationshipType WORKS_AT_TYPE = new PartyRelationshipType(WORKS_AT,
            "a person is employed at a kitchen site",
            Set.of(new PartyRelationshipConstraint(KITCHEN_SITE, KITCHEN_STAFF)));

    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    private final SiteRepository sites;

    KitchenDirectory(PartyManager parties, PartyRelationshipManager manager, SiteRepository sites) {
        this.parties = parties;
        this.manager = manager;
        this.sites = sites;
    }

    /**
     * Defines the kitchen's role and relationship types, and the {@link KitchenRoleTypes#KITCHEN_MANAGER} type that
     * sign-off reads; defining them again changes nothing. It runs once the app is ready, and again before anything
     * that needs the types, in case something ran before that.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void defineTypes() {
        manager.defineRoleType(BUSINESS_TYPE);
        manager.defineRoleType(SITE_TYPE);
        manager.defineRoleType(STAFF_TYPE);
        manager.defineRelationshipType(SITE_OF_TYPE);
        manager.defineRelationshipType(WORKS_AT_TYPE);
        manager.defineRoleType(KitchenRoleTypes.KITCHEN_MANAGER);
    }

    /**
     * Makes {@code siteOrganization} a site of {@code business}, in {@code zone}: each gets its kitchen role (the
     * business keeps the one it has), and the site becomes {@code Site of} the business.
     */
    public SiteEntity addSite(PartyIdentifier business, PartyIdentifier siteOrganization, ZoneId zone) {
        party(business);
        party(siteOrganization);
        if (business.equals(siteOrganization)) {
            throw new IllegalArgumentException("a site can't be its own business");
        }
        if (sites.findByPartyId(siteOrganization.identifier()).isPresent()) {
            throw alreadyASite(siteOrganization);
        }
        defineTypes();
        PartyRole businessRole = roleOf(business, KITCHEN_BUSINESS)
                .orElseGet(() -> manager.assignRole(business, BUSINESS_TYPE));
        PartyRole siteRole = roleOf(siteOrganization, KITCHEN_SITE)
                .orElseGet(() -> manager.assignRole(siteOrganization, SITE_TYPE));
        manager.formRelationship(businessRole.id(), siteRole.id(), SITE_OF_TYPE);
        // The check above answers the usual case; the unique key decides a race for the same organization.
        try {
            return sites.saveAndFlush(new SiteEntity(UUID.randomUUID().toString(), siteOrganization.identifier(),
                    business.identifier(), zone.getId()));
        } catch (DataIntegrityViolationException e) {
            throw UniqueKeys.conflictIf(e, "uq_kitchen_site", () -> alreadyASite(siteOrganization));
        }
    }

    /** Employs {@code person} at the site: they play {@code Kitchen staff} (given it if not) and work at it. */
    public void employ(String siteId, PartyIdentifier person) {
        SiteEntity site = site(siteId);
        party(person);
        if (worksAt(site, person)) {
            return;
        }
        defineTypes();
        PartyRole staffRole = roleOf(person, KITCHEN_STAFF).orElseGet(() -> manager.assignRole(person, STAFF_TYPE));
        manager.formRelationship(siteRole(site).id(), staffRole.id(), WORKS_AT_TYPE);
    }

    /** Whether {@code person} is employed at the site: a {@code Works at} from its site role to their staff role. */
    @Transactional(readOnly = true)
    public boolean worksAt(String siteId, PartyIdentifier person) {
        return worksAt(site(siteId), person);
    }

    /** Whether {@code person} holds a role of the named type. */
    @Transactional(readOnly = true)
    public boolean holdsRoleType(PartyIdentifier person, String roleType) {
        return roleOf(person, roleType).isPresent();
    }

    /** The people employed at the site, by name, each with the role types they hold. */
    @Transactional(readOnly = true)
    public List<StaffView> staff(String siteId) {
        return staffOf(site(siteId)).stream()
                .map(this::staffMember)
                .sorted(Comparator.comparing(StaffView::name))
                .toList();
    }

    /** {@code person} as the site's staff list shows them. */
    @Transactional(readOnly = true)
    public StaffView staffMember(PartyIdentifier person) {
        return new StaffView(person.identifier(), party(person).name(),
                manager.rolesOf(person).stream().map(role -> role.type().name()).distinct().sorted().toList());
    }

    /** The site with this id; an unknown one is a {@link NoSuchElementException}. */
    @Transactional(readOnly = true)
    public SiteEntity site(String siteId) {
        return sites.findById(siteId).orElseThrow(() -> new NoSuchElementException("no site " + siteId));
    }

    @Transactional(readOnly = true)
    public List<SiteEntity> sites() {
        return sites.findAll();
    }

    /** The site with its own and its business's names. */
    @Transactional(readOnly = true)
    public SiteSummaryView summary(SiteEntity site) {
        return new SiteSummaryView(site.id(), site.partyId(), nameOf(site.partyId()), site.businessPartyId(),
                nameOf(site.businessPartyId()), site.timeZone());
    }

    private static KitchenConflictException alreadyASite(PartyIdentifier organization) {
        return new KitchenConflictException(organization.identifier() + " is already a kitchen site");
    }

    private boolean worksAt(SiteEntity site, PartyIdentifier person) {
        return staffOf(site).contains(person);
    }

    private List<PartyIdentifier> staffOf(SiteEntity site) {
        PartyRole siteRole = siteRole(site);
        return manager.relationshipsOf(siteRole.id()).stream()
                .filter(relationship -> relationship.type().name().equals(WORKS_AT))
                .filter(relationship -> relationship.client().equals(siteRole.id()))
                .map(PartyRelationship::supplier)
                .map(role -> manager.findRole(role).orElseThrow().party())
                .distinct()
                .toList();
    }

    private PartyRole siteRole(SiteEntity site) {
        return roleOf(new PartyIdentifier(site.partyId()), KITCHEN_SITE).orElseThrow();
    }

    private Optional<PartyRole> roleOf(PartyIdentifier party, String roleType) {
        return manager.rolesOf(party).stream().filter(role -> role.type().name().equals(roleType)).findFirst();
    }

    private String nameOf(String partyId) {
        return party(new PartyIdentifier(partyId)).name();
    }

    /** A party the request names; one that doesn't exist is the client's mistake. */
    private Party party(PartyIdentifier id) {
        return parties.findPartyByPartyIdentifier(id)
                .orElseThrow(() -> new IllegalArgumentException("no party " + id.identifier()));
    }
}
