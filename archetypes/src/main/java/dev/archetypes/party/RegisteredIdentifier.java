package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.Objects;

/**
 * An identifier issued to a party by an outside authority, such as a VAT or company registration number (§4.7).
 *
 * <p>Deliberately not a {@link dev.archetypes.common.UniqueIdentifier}: the party's own system can't guarantee
 * that an outside authority's identifiers are unique.
 *
 * @param identifier the value issued
 * @param type what kind of identifier it is, e.g. {@code "VAT"}; nullable
 * @param registrationAuthority who issued it
 * @param validity when it applies
 */
public record RegisteredIdentifier(
        String identifier, String type, String registrationAuthority, ValidityPeriod validity) {

    public RegisteredIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        Preconditions.requireNullOrNonBlank(type, "type");
        Preconditions.requireNonBlank(registrationAuthority, "registrationAuthority");
        Objects.requireNonNull(validity, "validity");
    }
}
