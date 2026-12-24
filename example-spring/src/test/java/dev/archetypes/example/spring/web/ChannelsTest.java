package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ChannelsTest {

    private static final TelecomAddress FIRST_PHONE = new TelecomAddress("44", null, "0161", "4960000", null, "work");
    private static final TelecomAddress SECOND_PHONE = new TelecomAddress("44", null, "0161", "4960001", null, "home");
    private static final EmailAddress FIRST_EMAIL = new EmailAddress("bob@example.com");
    private static final EmailAddress SECOND_EMAIL = new EmailAddress("bob@home.example");
    private static final GeographicAddress FIRST_POSTAL =
            new GeographicAddress(List.of("2 Mill Road"), "Leeds", null, null, IsoCountryCode.of("GB"));
    private static final GeographicAddress SECOND_POSTAL =
            new GeographicAddress(List.of("3 Mill Road"), "Leeds", null, null, IsoCountryCode.of("GB"));

    private static Person bob(Address... addresses) {
        return new Person(PartyIdentifier.random(), PersonName.of("Bob", "Jones"), List.of(), IsoGender.MALE, null,
                null, List.of(), Arrays.stream(addresses).map(a -> new AddressProperties(a, Set.of("home"))).toList());
    }

    private final Person everything = bob(new WebPageAddress("https://bob.example"), FIRST_EMAIL, FIRST_POSTAL,
            FIRST_PHONE, SECOND_EMAIL, SECOND_PHONE, SECOND_POSTAL);

    @Test
    void picksTheFirstAddressOfTheChannelsKind() {
        assertThat(Channels.addressOf(everything, "PHONE")).isEqualTo(FIRST_PHONE);
        assertThat(Channels.addressOf(everything, "EMAIL")).isEqualTo(FIRST_EMAIL);
        assertThat(Channels.addressOf(everything, "POSTAL")).isEqualTo(FIRST_POSTAL);
    }

    @Test
    void aPartyWithoutSuchAnAddressCantBeReachedThatWay() {
        Person bob = bob(FIRST_POSTAL);
        assertThatThrownBy(() -> Channels.addressOf(bob, "EMAIL")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bob Jones has no email address");
        assertThatThrownBy(() -> Channels.addressOf(bob, "PHONE")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bob Jones has no phone address");
        assertThatThrownBy(() -> Channels.addressOf(bob(FIRST_EMAIL), "POSTAL"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Bob Jones has no postal address");
    }

    @Test
    void anUnknownChannelIsRefused() {
        assertThatThrownBy(() -> Channels.addressOf(everything, "FAX")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("channel must be one of EMAIL, PHONE, POSTAL: FAX");
        assertThatThrownBy(() -> Channels.addressOf(everything, null)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("channel must be one of EMAIL, PHONE, POSTAL: null");
    }
}
