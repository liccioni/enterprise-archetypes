package dev.archetypes.example.spring.crm;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CrmJsonTest {

    private static final PartyRoleIdentifier BOB = new PartyRoleIdentifier("bob-customer");
    private static final PartyRoleIdentifier CAROL = new PartyRoleIdentifier("carol-csr");
    private static final PartyRoleIdentifier DAN = new PartyRoleIdentifier("dan-csr");
    private static final PartyRoleIdentifier EVE = new PartyRoleIdentifier("eve-agent");

    private static CustomerServiceCase roundTrip(CustomerServiceCase serviceCase) {
        return CrmJson.serviceCase(Json.read(Json.write(CrmJson.serviceCase(serviceCase))));
    }

    @Test
    @DisplayName("§6.6–6.7 a case survives the round trip whole: threads, communications, actions, outcomes")
    void roundTripsAFullCase() {
        CustomerServiceCase serviceCase = CrmFixtures.fullCase(BOB, CAROL, DAN, EVE);

        CustomerServiceCase reloaded = roundTrip(serviceCase);

        assertThat(reloaded).isEqualTo(serviceCase);
        assertSameFields(reloaded, serviceCase);
    }

    @Test
    @DisplayName("§6.6 an open case with nothing optional set survives the round trip")
    void roundTripsABareCase() {
        CustomerServiceCase serviceCase = CrmFixtures.bareCase(BOB, CAROL);

        assertSameFields(roundTrip(serviceCase), serviceCase);
    }

    @Test
    @DisplayName("a communication's participants are written sorted, so a case always writes the same JSON")
    void participantsSorted() {
        String json = Json.write(CrmJson.serviceCase(CrmFixtures.fullCase(BOB, CAROL, DAN, EVE)));

        assertThat(json).contains("\"participants\":[\"bob-customer\",\"eve-agent\"]");
    }
}
