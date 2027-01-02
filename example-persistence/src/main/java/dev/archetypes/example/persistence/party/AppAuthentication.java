package dev.archetypes.example.persistence.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartyAuthentication;

/**
 * This app's {@link PartyAuthentication}s (§4.9): how a party was authenticated before signing, and as whom.
 *
 * <p>Each is an audit fact, not a credential. None holds a secret — never a password, its hash, a token, a private
 * key or the certificate itself — and none of its fields may be given one. Checking the credential is the security
 * system's job and happens before the signature is made; when it happened is the signature's own {@code when}.
 */
public sealed interface AppAuthentication extends PartyAuthentication {

    /**
     * The party signed in with a user ID and password.
     *
     * @param userId the account the party signed in with; never the password
     */
    record PasswordCheck(String userId) implements AppAuthentication {

        public PasswordCheck {
            Preconditions.requireNonBlank(userId, "userId");
        }
    }

    /**
     * The party presented a digital certificate from a trusted issuer.
     *
     * @param issuer the certificate's issuer, e.g. its distinguished name
     * @param serialNumber the certificate's serial number, unique per issuer
     */
    record CertificateCheck(String issuer, String serialNumber) implements AppAuthentication {

        public CertificateCheck {
            Preconditions.requireNonBlank(issuer, "issuer");
            Preconditions.requireNonBlank(serialNumber, "serialNumber");
        }
    }
}
