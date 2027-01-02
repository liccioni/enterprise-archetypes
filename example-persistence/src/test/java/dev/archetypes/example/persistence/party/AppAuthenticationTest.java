package dev.archetypes.example.persistence.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.party.PartyAuthentication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppAuthenticationTest {

    @Test
    @DisplayName("§4.9 the app's authentications are PartyAuthentications that compare by value")
    void areValues() {
        PartyAuthentication password = new PasswordCheck("alice");
        PartyAuthentication certificate = new CertificateCheck("CN=Acme CA", "04:A1:9F");

        assertThat(password).isEqualTo(new PasswordCheck("alice")).isNotEqualTo(new PasswordCheck("bob"));
        assertThat(certificate).isEqualTo(new CertificateCheck("CN=Acme CA", "04:A1:9F"))
                .isNotEqualTo(new CertificateCheck("CN=Acme CA", "04:A1:A0"));
    }

    @Test
    @DisplayName("a password check needs the account the party signed in with")
    void passwordCheckNeedsAUserId() {
        assertThatThrownBy(() -> new PasswordCheck(null))
                .isInstanceOf(NullPointerException.class).hasMessage("userId");
        assertThatThrownBy(() -> new PasswordCheck(" "))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("userId must not be blank");
    }

    @Test
    @DisplayName("a certificate check needs the certificate's issuer and serial number")
    void certificateCheckNeedsIssuerAndSerialNumber() {
        assertThatThrownBy(() -> new CertificateCheck(null, "1"))
                .isInstanceOf(NullPointerException.class).hasMessage("issuer");
        assertThatThrownBy(() -> new CertificateCheck("", "1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("issuer must not be blank");
        assertThatThrownBy(() -> new CertificateCheck("CN=Acme CA", null))
                .isInstanceOf(NullPointerException.class).hasMessage("serialNumber");
        assertThatThrownBy(() -> new CertificateCheck("CN=Acme CA", " "))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("serialNumber must not be blank");
    }
}
