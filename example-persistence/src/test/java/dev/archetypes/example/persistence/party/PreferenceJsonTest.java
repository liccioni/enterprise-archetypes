package dev.archetypes.example.persistence.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.SystemOfUnits;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

class PreferenceJsonTest {

    private static final PreferenceOption YES = new PreferenceOption("yes", null);

    private static Preference about(UniqueIdentifier thing) {
        return new Preference(new PreferenceType("wanted", null, List.of(YES), thing), YES);
    }

    static Stream<UniqueIdentifier> everyLibraryIdentifier() {
        return Stream.of(new PartyIdentifier("p"), new PartyRoleIdentifier("r"), new ProductIdentifier("t"),
                new SerialNumber("s"), new BatchIdentifier("b"), new OrderIdentifier("o"),
                new OrderLineIdentifier("l"), new ReservationIdentifier("v"), new CommunicationIdentifier("c"),
                new CustomerServiceCaseIdentifier("k"));
    }

    @ParameterizedTest
    @MethodSource("everyLibraryIdentifier")
    void aThingKeepsItsKindOfIdentifier(UniqueIdentifier thing) {
        List<Preference> back = PreferenceJson.fromJson(PreferenceJson.toJson(List.of(about(thing)), "x"));

        assertThat(back.getFirst().type().thing()).isEqualTo(thing).hasSameClassAs(thing);
    }

    @Test
    void aWeightKeepsAUnitOutsideTheBooksCatalogue() {
        BaseUnit stone = new BaseUnit("stone", "st", "fourteen pounds", new SystemOfUnits("imperial", "UK"));
        BaseUnit score = new BaseUnit("score", null, null, null);
        List<Preference> preferences = List.of(new Preference(new PreferenceType("weight class", null, List.of(YES),
                        null), YES, new Quantity(new BigDecimal("12.0"), stone)),
                new Preference(new PreferenceType("rating", null, List.of(YES), null), YES,
                        new Quantity(new BigDecimal("3"), score)));

        assertThat(PreferenceJson.fromJson(PreferenceJson.toJson(preferences, "x"))).isEqualTo(preferences);
    }

    @Test
    void noPreferencesIsStoredAsNothing() {
        assertThat(PreferenceJson.toJson(List.of(), "x")).isNull();
        assertThat(PreferenceJson.fromJson(null)).isEmpty();
        assertThat(PreferenceJson.fromJson("[]")).isEmpty();
    }

    @Test
    void anUnknownKindOfThingIsRefusedOnRead() {
        String json = "[{\"type\":{\"name\":\"wanted\",\"options\":[{\"name\":\"yes\"}],"
                + "\"thing\":{\"kind\":\"Mystery\",\"identifier\":\"m\"}},\"option\":\"yes\"}]";

        assertThatThrownBy(() -> PreferenceJson.fromJson(json))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Mystery");
    }

    @Test
    void aStoredOptionTheTypeNoLongerOffersIsRefusedOnRead() {
        String json = "[{\"type\":{\"name\":\"wanted\",\"options\":[{\"name\":\"yes\"}]},\"option\":\"no\"}]";

        assertThatThrownBy(() -> PreferenceJson.fromJson(json))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("stored preference chooses no, which type wanted doesn't offer");
    }

    @Test
    void aNullThingReadsAsNone() {
        String json = "[{\"type\":{\"name\":\"wanted\",\"options\":[{\"name\":\"yes\"}],\"thing\":null},"
                + "\"option\":\"yes\"}]";

        assertThat(PreferenceJson.fromJson(json)).containsExactly(about(null));
    }
}
