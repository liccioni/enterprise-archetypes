package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.StaffView;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Sites and the people who work at them, as roles and relationships in the shared store (Calls 1 and 2). */
@SpringBootTest
class KitchenDirectoryTest {

    private static final ZoneId LONDON = ZoneId.of("Europe/London");

    @Autowired
    KitchenDirectory directory;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    private KitchenFixtures fixtures;
    private PartyIdentifier harbour;
    private PartyIdentifier cafe;

    @BeforeEach
    void business() {
        fixtures = new KitchenFixtures(parties, manager);
        harbour = fixtures.organization("Harbour Kitchens Ltd");
        cafe = fixtures.organization("Harbour Cafe");
    }

    @Test
    void findsTheSeededTypesByName() {
        assertThat(directory.roleType(KitchenDirectory.KITCHEN_BUSINESS).name())
                .isEqualTo(KitchenDirectory.KITCHEN_BUSINESS);
        assertThat(directory.roleType(KitchenDirectory.KITCHEN_SITE).name()).isEqualTo(KitchenDirectory.KITCHEN_SITE);
        assertThat(directory.roleType(KitchenDirectory.KITCHEN_STAFF).name()).isEqualTo(KitchenDirectory.KITCHEN_STAFF);
        assertThat(directory.relationshipType(KitchenDirectory.SITE_OF).name()).isEqualTo(KitchenDirectory.SITE_OF);
        assertThat(directory.relationshipType(KitchenDirectory.WORKS_AT).name()).isEqualTo(KitchenDirectory.WORKS_AT);
    }

    @Test
    void aTypeTheMigrationsDidNotSeedIsAConfigurationError() {
        assertThatThrownBy(() -> directory.roleType("Sommelier " + fixtures.suffix))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no role type named Sommelier")
                .hasMessageContaining("db/kitchen");
        assertThatThrownBy(() -> directory.relationshipType("Supplies " + fixtures.suffix))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no relationship type named Supplies");
    }

    @Test
    void aSiteIsTheBusinesssSiteOf() {
        SiteEntity site = directory.addSite(harbour, cafe, LONDON);

        assertThat(site.partyId()).isEqualTo(cafe.identifier());
        assertThat(site.businessPartyId()).isEqualTo(harbour.identifier());
        assertThat(site.timeZone()).isEqualTo("Europe/London");
        PartyRole business = manager.rolesOf(harbour).getFirst();
        PartyRole siteRole = manager.rolesOf(cafe).getFirst();
        assertThat(business.type().name()).isEqualTo(KitchenDirectory.KITCHEN_BUSINESS);
        assertThat(siteRole.type().name()).isEqualTo(KitchenDirectory.KITCHEN_SITE);
        assertThat(manager.relationshipsOf(siteRole.id())).extracting(PartyRelationship::client,
                PartyRelationship::supplier, relationship -> relationship.type().name())
                .containsExactly(tuple(business.id(), siteRole.id(),
                        KitchenDirectory.SITE_OF));
        assertThat(directory.site(site.id())).isNotNull();
        assertThat(directory.sites()).extracting(SiteEntity::id).contains(site.id());
    }

    @Test
    void aBusinessMayRunMoreThanOneSite() {
        PartyIdentifier central = fixtures.organization("Central Kitchen");
        directory.addSite(harbour, cafe, LONDON);
        directory.addSite(harbour, central, LONDON);

        assertThat(manager.rolesOf(harbour)).hasSize(1);
        assertThat(manager.relationshipsOf(manager.rolesOf(harbour).getFirst().id())).hasSize(2);
    }

    @Test
    void anOrganizationIsOneSite() {
        directory.addSite(harbour, cafe, LONDON);

        assertThatThrownBy(() -> directory.addSite(harbour, cafe, LONDON))
                .isInstanceOf(KitchenConflictException.class)
                .hasMessageContaining(cafe.identifier());
    }

    @Test
    void aSiteNeedsKnownPartiesAndIsNotItsOwnBusiness() {
        PartyIdentifier nobody = PartyIdentifier.random();

        assertThatThrownBy(() -> directory.addSite(nobody, cafe, LONDON))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no party " + nobody.identifier());
        assertThatThrownBy(() -> directory.addSite(harbour, nobody, LONDON))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no party " + nobody.identifier());
        assertThatThrownBy(() -> directory.addSite(harbour, harbour, LONDON))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("a site can't be its own business");
    }

    @Test
    void anUnknownSiteIsNotFound() {
        assertThatThrownBy(() -> directory.site("nowhere"))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no site nowhere");
    }

    @Test
    void staffMustWorkAtTheSite() {
        SiteEntity site = directory.addSite(harbour, cafe, LONDON);
        SiteEntity central = directory.addSite(harbour, fixtures.organization("Central Kitchen"), LONDON);
        PartyIdentifier sam = fixtures.person("Sam", "Okafor");
        PartyIdentifier priya = fixtures.person("Priya", "Shah");

        directory.employ(site.id(), sam);

        assertThat(directory.worksAt(site.id(), sam)).isTrue();
        assertThat(directory.worksAt(site.id(), priya)).isFalse();
        assertThat(directory.worksAt(central.id(), sam)).isFalse();
        assertThat(directory.holdsRoleType(sam, KitchenDirectory.KITCHEN_STAFF)).isTrue();
        assertThat(directory.holdsRoleType(priya, KitchenDirectory.KITCHEN_STAFF)).isFalse();
    }

    @Test
    void someoneWorkingAtTwoSitesHoldsOneStaffRole() {
        SiteEntity site = directory.addSite(harbour, cafe, LONDON);
        SiteEntity central = directory.addSite(harbour, fixtures.organization("Central Kitchen"), LONDON);
        PartyIdentifier sam = fixtures.person("Sam", "Okafor");

        directory.employ(site.id(), sam);
        directory.employ(central.id(), sam);
        directory.employ(central.id(), sam);

        assertThat(directory.worksAt(central.id(), sam)).isTrue();
        assertThat(manager.rolesOf(sam)).hasSize(1);
        assertThat(directory.staff(central.id())).hasSize(1);
    }

    @Test
    void staffAreListedByNameWithTheirRoleTypes() {
        SiteEntity site = directory.addSite(harbour, cafe, LONDON);
        PartyIdentifier sam = fixtures.person("Sam", "Okafor");
        PartyIdentifier jo = fixtures.person("Jo", "Reed");
        manager.assignRole(sam, fixtures.openingChef());
        directory.employ(site.id(), sam);
        directory.employ(site.id(), jo);

        assertThat(directory.staff(site.id())).containsExactly(
                new StaffView(jo.identifier(), "Jo Reed " + fixtures.suffix, List.of("Kitchen staff")),
                new StaffView(sam.identifier(), "Sam Okafor " + fixtures.suffix,
                        List.of("Kitchen staff", "Opening chef " + fixtures.suffix)));
    }

    @Test
    void employingNeedsAKnownSiteAndPerson() {
        SiteEntity site = directory.addSite(harbour, cafe, LONDON);
        PartyIdentifier nobody = PartyIdentifier.random();

        assertThatThrownBy(() -> directory.employ("nowhere", fixtures.person("Sam", "Okafor")))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> directory.employ(site.id(), nobody))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no party " + nobody.identifier());
    }
}
