package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AddressTest {

    private static final IsoCountryCode GB = IsoCountryCode.of("GB");

    @Test
    @DisplayName("§4.10.1 a geographic address has at least one line and a country")
    void geographicAddressNeedsALineAndACountry() {
        assertThatThrownBy(() -> new GeographicAddress(List.of(), "London", null, "EC1A 1BB", GB))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeographicAddress(List.of("1 High St"), "London", null, "EC1A 1BB", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("country");
    }

    @Test
    void geographicAddressLinesAreCopiedAndNonBlank() {
        List<String> lines = new ArrayList<>(List.of("1 High St"));
        GeographicAddress address = new GeographicAddress(lines, "London", null, null, GB);
        lines.add("Flat 2");
        assertThat(address.addressLines()).containsExactly("1 High St");

        assertThatThrownBy(() -> new GeographicAddress(List.of(" "), null, null, null, GB))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void geographicAddressJoinsItsPartsSkippingNulls() {
        GeographicAddress address = new GeographicAddress(List.of("1 High St", "Flat 2"), "London", null,
                "EC1A 1BB", GB);
        assertThat(address.address()).isEqualTo("1 High St, Flat 2, London, EC1A 1BB, United Kingdom");
        assertThat(address.validity()).isEqualTo(ValidityPeriod.ALWAYS);
    }

    @Test
    @DisplayName("§4.10.2 a telecom address needs a number")
    void telecomAddressNeedsANumber() {
        assertThatThrownBy(() -> new TelecomAddress(null, null, null, null, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("number");
        assertThat(new TelecomAddress(null, null, null, "5550100", null, null).address()).isEqualTo("5550100");
    }

    @Test
    void telecomAddressFormatsAllItsParts() {
        TelecomAddress phone = new TelecomAddress("44", "0", "20", "79460000", "12", "landline");
        assertThat(phone.address()).isEqualTo("+44 (0) 20 79460000 ext. 12");
    }

    @Test
    @DisplayName("§4.10.3 an email address is user@domain")
    void emailAddressIsUserAtDomain() {
        assertThatThrownBy(() -> new EmailAddress("alice.example.com")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EmailAddress("@example.com")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EmailAddress("alice@")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new EmailAddress("alice@example.com").address()).isEqualTo("alice@example.com");
    }

    @Test
    @DisplayName("§4.10.4 a web page address is an absolute URL")
    void webPageAddressIsAnAbsoluteUrl() {
        assertThatThrownBy(() -> new WebPageAddress("not a url")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WebPageAddress("/relative/path")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WebPageAddress("mailto:bob@example.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("url must be absolute with a host: mailto:bob@example.com");
        assertThat(new WebPageAddress("https://acme.example").address()).isEqualTo("https://acme.example");
    }

    @Test
    @DisplayName("§4.10 every address is used for at least one purpose")
    void addressPropertiesNeedAUse() {
        EmailAddress email = new EmailAddress("alice@example.com");
        assertThatThrownBy(() -> new AddressProperties(email, Set.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AddressProperties(null, Set.of("work")))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("address");
    }

    @Test
    void addressPropertiesCopyTheirUses() {
        Set<String> uses = new HashSet<>(Set.of("work"));
        AddressProperties properties = new AddressProperties(new EmailAddress("alice@example.com"), uses);
        uses.add("home");
        assertThat(properties.uses()).containsExactly("work");
    }

    @Test
    void addressesCarryTheirValidity() {
        ValidityPeriod period = ValidityPeriod.from(java.time.Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(new EmailAddress("alice@example.com", period).validity()).isEqualTo(period);
        assertThatThrownBy(() -> new EmailAddress("alice@example.com", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("validity");
    }
}
