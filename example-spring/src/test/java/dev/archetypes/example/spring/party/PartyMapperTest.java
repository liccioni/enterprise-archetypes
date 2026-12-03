package dev.archetypes.example.spring.party;

import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.party.Party;
import java.util.stream.Stream;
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
}
