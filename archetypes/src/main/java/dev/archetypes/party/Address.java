package dev.archetypes.party;

import dev.archetypes.common.ValidityPeriod;

/** A way of contacting a party (§4.10). */
public sealed interface Address permits GeographicAddress, TelecomAddress, EmailAddress, WebPageAddress {

    /** The whole address as a single line of text. */
    String address();

    /** When the address applies. */
    ValidityPeriod validity();
}
