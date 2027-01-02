package dev.archetypes.example.persistence.party;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class PartyMapperTest {

    static Stream<Party> parties() {
        return Stream.of(PartyFixtures.fullPerson(), PartyFixtures.sparsePerson(), PartyFixtures.fullOrganization(),
                PartyFixtures.sparseOrganization());
    }

    @ParameterizedTest
    @MethodSource("parties")
    void roundTripsEveryField(Party party) {
        Party back = PartyMapper.toParty(PartyMapper.toEntity(party));

        assertThat(back).isEqualTo(party);
        assertThat(back.getClass()).isEqualTo(party.getClass());
        assertSameFields(back, party);
    }

    @ParameterizedTest
    @MethodSource("parties")
    void keysTheEntityByTheLibraryIdentifier(Party party) {
        assertThat(PartyMapper.toEntity(party).id).isEqualTo(party.id().identifier());
    }

    @Test
    void refusesAPreferenceAboutAThingItCannotName() {
        PreferenceOption email = new PreferenceOption("email", null);
        UniqueIdentifier hostThing = () -> "thing-1";
        Party withPreferences = new Organization(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"),
                List.of(), null, List.of(), List.of(),
                List.of(new Preference(new PreferenceType("contact by", null, List.of(email), hostThing), email)));

        assertThatThrownBy(() -> PartyMapper.toEntity(withPreferences))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contact by")
                .hasMessageContaining("acme");
    }

    @Test
    void noStoredPreferencesReadsAsNone() {
        PartyEntity entity = PartyMapper.toEntity(PartyFixtures.sparseOrganization());
        entity.preferences = null;

        assertThat(PartyMapper.toParty(entity).preferences()).isEmpty();
    }
}
