package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AddressViewTest {

    @Test
    void aTelecomAddressIsTheNumberAsDialled() {
        AddressView full = AddressView.of(new AddressProperties(
                new TelecomAddress("44", "0", "20", "79460000", "12", "landline"), Set.of("office")));
        assertThat(full.kind()).isEqualTo("TELECOM");
        assertThat(full.text()).isEqualTo("+44 0 20 79460000 ext. 12");
        assertThat(AddressView.text(new TelecomAddress(null, null, null, "79460000", null, null)))
                .isEqualTo("79460000");
    }

    @Test
    void aWebPageIsItsUrl() {
        AddressView view = AddressView.of(new AddressProperties(new WebPageAddress("https://acme.example"),
                Set.of("sales", "about")));
        assertThat(view.kind()).isEqualTo("WEB_PAGE");
        assertThat(view.text()).isEqualTo("https://acme.example");
        assertThat(view.uses()).containsExactly("about", "sales");
    }

    @Test
    void aGeographicAddressLeavesOutWhatItLacks() {
        assertThat(AddressView.text(new GeographicAddress(List.of("1 Factory Lane", "Unit 4"), "Sheffield",
                "South Yorkshire", "S1 2AB", IsoCountryCode.of("GB"))))
                .isEqualTo("1 Factory Lane, Unit 4, Sheffield, South Yorkshire, S1 2AB, GB");
        assertThat(AddressView.text(new GeographicAddress(List.of("1 Factory Lane"), null, null, null,
                IsoCountryCode.of("GB")))).isEqualTo("1 Factory Lane, GB");
    }
}
