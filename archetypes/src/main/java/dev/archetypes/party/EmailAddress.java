package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.Objects;

/**
 * An email address (§4.10.3).
 *
 * <p>Checked only for the shape {@code user@domain}; full RFC 5322 validation is left to the host app.
 *
 * @param emailAddress e.g. {@code alice@example.com}
 * @param validity when the address applies
 */
public record EmailAddress(String emailAddress, ValidityPeriod validity) implements Address {

    public EmailAddress {
        Preconditions.requireNonBlank(emailAddress, "emailAddress");
        if (!emailAddress.matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalArgumentException("emailAddress must be user@domain: " + emailAddress);
        }
        Objects.requireNonNull(validity, "validity");
    }

    /** An address valid always. */
    public EmailAddress(String emailAddress) {
        this(emailAddress, ValidityPeriod.ALWAYS);
    }

    @Override
    public String address() {
        return emailAddress;
    }
}
