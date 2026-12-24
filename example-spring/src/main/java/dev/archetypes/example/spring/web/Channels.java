package dev.archetypes.example.spring.web;

import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.Party;
import dev.archetypes.party.TelecomAddress;
import java.util.Locale;

/**
 * The address a communication goes from or to (§6.6), picked from the party's addresses by the channel a request
 * names: the party's first {@link TelecomAddress} for {@code PHONE}, {@link EmailAddress} for {@code EMAIL} and
 * {@link GeographicAddress} for {@code POSTAL}.
 */
final class Channels {

    private Channels() {}

    /**
     * @throws IllegalArgumentException if the channel isn't one of the three, or the party has no address of its kind
     */
    static Address addressOf(Party party, String channel) {
        Class<? extends Address> kind = switch (String.valueOf(channel)) {
            case "PHONE" -> TelecomAddress.class;
            case "EMAIL" -> EmailAddress.class;
            case "POSTAL" -> GeographicAddress.class;
            default -> throw new IllegalArgumentException("channel must be one of EMAIL, PHONE, POSTAL: " + channel);
        };
        return party.addresses().stream()
                .map(AddressProperties::address)
                .filter(kind::isInstance)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        party.name() + " has no " + channel.toLowerCase(Locale.ROOT) + " address"));
    }
}
