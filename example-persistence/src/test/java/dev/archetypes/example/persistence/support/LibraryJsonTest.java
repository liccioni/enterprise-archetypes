package dev.archetypes.example.persistence.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import dev.archetypes.party.Address;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.PartyAuthentication;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class LibraryJsonTest {

    static final Instant WHEN = Instant.parse("2026-07-01T12:00:00.123456789Z");
    static final PartyIdentifier ALICE = new PartyIdentifier("alice");

    /** A host type the app doesn't own. */
    record SessionToken(String token) implements PartyAuthentication {}

    private static PartySignature roundTrip(PartySignature signature) {
        return LibraryJson.signature(Json.read(Json.write(LibraryJson.signature(signature))));
    }

    @Test
    @DisplayName("§4.8 a signature checked by password survives the round trip")
    void roundTripsAPasswordCheck() {
        PartySignature signature = new PartySignature(ALICE, WHEN, "approved", new PasswordCheck("alice@acme"));

        assertThat(Json.write(LibraryJson.signature(signature)))
                .contains("\"authentication\":{\"type\":\"PasswordCheck\",\"userId\":\"alice@acme\"}");
        assertThat(roundTrip(signature)).isEqualTo(signature);
    }

    @Test
    @DisplayName("§4.8 a signature checked by certificate survives the round trip")
    void roundTripsACertificateCheck() {
        PartySignature signature = new PartySignature(ALICE, WHEN, null, new CertificateCheck("CN=Acme CA", "04:A1"));

        assertThat(Json.write(LibraryJson.signature(signature))).contains(
                "\"authentication\":{\"type\":\"CertificateCheck\",\"issuer\":\"CN=Acme CA\",\"serialNumber\":\"04:A1\"}");
        assertThat(roundTrip(signature)).isEqualTo(signature);
    }

    @Test
    @DisplayName("a signature without an authentication writes the same JSON as before, and reads back")
    void aSignatureWithoutAnAuthenticationIsUnchanged() {
        PartySignature signature = new PartySignature(ALICE, WHEN, "approved", null);

        assertThat(Json.write(LibraryJson.signature(signature)))
                .isEqualTo("{\"partyIdentifier\":\"alice\",\"when\":\"2026-07-01T12:00:00.123456789Z\","
                        + "\"reason\":\"approved\"}");
        assertThat(roundTrip(signature)).isEqualTo(signature);
        assertThat(LibraryJson.signature(Json.read("{\"partyIdentifier\":\"alice\",\"when\":\"2026-07-01T12:00:00Z\","
                + "\"authentication\":null}")).authentication()).isNull();
    }

    @Test
    @DisplayName("a signature whose authentication is not the app's own type is refused on save")
    void refusesAForeignAuthentication() {
        PartySignature signature = new PartySignature(ALICE, WHEN, null, new SessionToken("secret"));

        assertThatThrownBy(() -> LibraryJson.signature(signature))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("authentication")
                .hasMessageContaining(SessionToken.class.getName())
                .hasMessageNotContaining("secret");
    }

    @Test
    @DisplayName("an unknown authentication type is refused on load")
    void refusesAnUnknownAuthenticationType() {
        String json = "{\"partyIdentifier\":\"alice\",\"when\":\"2026-07-01T12:00:00Z\","
                + "\"authentication\":{\"type\":\"Fingerprint\"}}";

        assertThatThrownBy(() -> LibraryJson.signature(Json.read(json)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown authentication type Fingerprint");
    }

    @Test
    @DisplayName("§5.11 a party summary survives the round trip, with and without its optional fields")
    void roundTripsPartySummaries() {
        PartySummary full = new PartySummary(ALICE, new PartyRoleIdentifier("buyer-1"), "Alice Smith",
                "1 High Street, London", "+44 20 7946 0000", "alice@example.com");
        PartySummary sparse = new PartySummary(null, null, "Bob Jones", "2 Low Road, Leeds", null, null);

        for (PartySummary summary : java.util.List.of(full, sparse)) {
            assertThat(LibraryJson.partySummary(Json.read(Json.write(LibraryJson.partySummary(summary)))))
                    .isEqualTo(summary);
        }
        assertThat(LibraryJson.partySummary((PartySummary) null)).isNull();
        assertThat(LibraryJson.partySummary((tools.jackson.databind.JsonNode) null)).isNull();
        assertThat(LibraryJson.partySummary(Json.read("null"))).isNull();
        assertThat(LibraryJson.partySummary(Json.read("{}").path("summary"))).isNull();
    }

    private static Address roundTrip(Address address) {
        return LibraryJson.address(Json.read(Json.write(LibraryJson.address(address))));
    }

    @Test
    @DisplayName("§4.10 every kind of address survives the round trip, with every field and with only the mandatory ones")
    void roundTripsAddresses() {
        ValidityPeriod validity = ValidityPeriod.between(WHEN, WHEN.plusSeconds(86_400));
        List<Address> addresses = List.of(
                new GeographicAddress(List.of("1 High Street", "Flat 2"), "London", "Greater London", "SW1A 1AA",
                        new IsoCountryCode("GB", "United Kingdom", "GBR", "826",
                                "United Kingdom of Great Britain and Northern Ireland", "the UK"),
                        validity),
                new GeographicAddress(List.of("Hauptstrasse 1"), null, null, null, new IsoCountryCode("DE", "Germany")),
                new TelecomAddress("44", "0", "20", "79460000", "12", "mobile", ValidityPeriod.from(WHEN)),
                new TelecomAddress(null, null, null, "79460000", null, null),
                new EmailAddress("alice@example.com", validity),
                new EmailAddress("bob@example.com"),
                new WebPageAddress("https://acme.example/support", validity),
                new WebPageAddress("https://acme.example"));

        for (Address address : addresses) {
            assertThat(roundTrip(address)).isEqualTo(address);
        }
    }

    @Test
    @DisplayName("§4.10 an address's JSON names its kind")
    void addressJsonNamesItsKind() {
        assertThat(Json.write(LibraryJson.address(new EmailAddress("alice@example.com"))))
                .isEqualTo("{\"kind\":\"EMAIL\",\"validFrom\":null,\"validTo\":null,"
                        + "\"emailAddress\":\"alice@example.com\"}");
    }

    @Test
    @DisplayName("an unknown kind of address is refused on load")
    void refusesAnUnknownAddressKind() {
        assertThatThrownBy(() -> LibraryJson.address(Json.read("{\"kind\":\"PIGEON\"}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown address kind PIGEON");
    }

    @Test
    void roundTripsMoneyByCurrencyCode() {
        CurrencyRegistry currencies = new CurrencyRegistry();
        Money money = new Money(new BigDecimal("12.50"), currencies.currency("EUR"));

        ObjectNode node = LibraryJson.money(money, currencies);

        assertThat(Json.requiredString(node, "currency")).isEqualTo("EUR");
        assertThat(LibraryJson.money(Json.read(Json.write(node)), currencies)).isEqualTo(money);
    }
}
