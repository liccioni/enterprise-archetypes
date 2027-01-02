package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.store.SiteRepository;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Two requests racing to make one organization a site: both pass the check for an existing site, and the database's
 * unique key decides. The loser is a conflict, and the roles and relationship it began are rolled back.
 */
@SpringBootTest
class SiteRaceTest {

    @MockitoSpyBean
    SiteRepository sites;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Test
    void aSiteLostToARaceIsAConflict() {
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        PartyIdentifier harbour = fixtures.organization("Harbour Kitchens Ltd");
        PartyIdentifier cafe = fixtures.organization("Harbour Cafe");
        sites.saveAndFlush(new SiteEntity(UUID.randomUUID().toString(), cafe.identifier(), harbour.identifier(),
                "Europe/London"));
        doReturn(Optional.empty()).when(sites).findByPartyId(cafe.identifier());

        assertThatThrownBy(() -> directory.addSite(harbour, cafe, ZoneId.of("Europe/London")))
                .isInstanceOf(KitchenConflictException.class)
                .hasMessage(cafe.identifier() + " is already a kitchen site");
        assertThat(manager.rolesOf(cafe)).isEmpty();
        assertThat(manager.rolesOf(harbour)).isEmpty();
    }
}
