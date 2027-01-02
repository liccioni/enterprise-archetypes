package dev.archetypes.example.persistence.web;

import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One of a party's addresses (§4.11–4.15), as the API shows it: its kind, one readable line, what it is used for
 * (sorted) and when it applies (either end may be open).
 */
public record AddressView(String kind, String text, List<String> uses, Instant validFrom, Instant validTo) {

    static AddressView of(AddressProperties properties) {
        var address = properties.address();
        String kind = switch (address) {
            case GeographicAddress a -> "GEOGRAPHIC";
            case TelecomAddress a -> "TELECOM";
            case EmailAddress a -> "EMAIL";
            case WebPageAddress a -> "WEB_PAGE";
        };
        return new AddressView(kind, text(address), properties.uses().stream().sorted().toList(),
                address.validity().validFrom(), address.validity().validTo());
    }

    /** The address as one readable line: its view's {@code text}, and a communication's {@code from} or {@code to}. */
    public static String text(Address address) {
        return switch (address) {
            case GeographicAddress a -> join(", ", Stream.concat(a.addressLines().stream(),
                    Stream.of(a.city(), a.regionOrState(), a.zipOrPostCode(), a.country().alpha2Code())));
            case TelecomAddress a -> join(" ", Stream.of(a.countryCode() == null ? null : "+" + a.countryCode(),
                    a.nationalDirectDialingPrefix(), a.areaCode(), a.number(),
                    a.extension() == null ? null : "ext. " + a.extension()));
            case EmailAddress a -> a.emailAddress();
            case WebPageAddress a -> a.url();
        };
    }

    private static String join(String separator, Stream<String> parts) {
        return parts.filter(Objects::nonNull).filter(part -> !part.isBlank()).collect(Collectors.joining(separator));
    }
}
