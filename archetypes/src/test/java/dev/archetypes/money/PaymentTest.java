package dev.archetypes.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaymentTest {

    static final Currency GBP = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));
    static final Currency EUR = Currency.iso("EUR", "€", "c", List.of(IsoCountryCode.of("FR")));
    static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    static final Instant T2 = Instant.parse("2026-12-02T09:00:00Z");
    static final Instant T3 = Instant.parse("2026-12-03T09:00:00Z");
    static final Instant EXPIRY = Instant.parse("2029-12-31T00:00:00Z");

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    static Check check(String payee) {
        return new Check("Bob Jones", "12345678", "000101", payee, T1, "High Street Bank", "1 High Street, London",
                "20-00-00");
    }

    static PaymentCard card(Instant validFrom, CardAccount account) {
        return new PaymentCard("Visa", "4111111111111111", "MR B JONES", EXPIRY, "1 Acacia Avenue, London",
                validFrom, null, account);
    }

    @Test
    @DisplayName("§11.9 a payment is an amount, with optional dates and method")
    void amountAndOptionalParts() {
        Payment bare = new Payment(gbp("31.73"));
        Payment full = new Payment(gbp("31.73"), T1, T2, T1, T3, new Cash());

        assertThat(bare.amount()).isEqualTo(gbp("31.73"));
        assertThat(bare.dateMade()).isNull();
        assertThat(bare.dateReceived()).isNull();
        assertThat(bare.dateDue()).isNull();
        assertThat(bare.dateCleared()).isNull();
        assertThat(bare.method()).isNull();
        assertThat(full.method()).isEqualTo(new Cash());
        assertThat(full.dateCleared()).isEqualTo(T3);
        assertThatThrownBy(() -> new Payment(null)).isInstanceOf(NullPointerException.class).hasMessage("amount");
    }

    @Test
    @DisplayName("§11.9 a payment's dates are in order")
    void datesInOrder() {
        assertThatThrownBy(() -> new Payment(gbp("10"), T2, null, null, T1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new Payment(gbp("10"), T2, null, null, T2, null).dateCleared()).isEqualTo(T2);
        assertThat(new Payment(gbp("10"), null, null, null, T1, null).dateCleared()).isEqualTo(T1);
    }

    @Test
    @DisplayName("§11.9.1 cash carries nothing")
    void cash() {
        PaymentMethod method = new Cash();

        assertThat(method).isEqualTo(new Cash());
    }

    @Test
    @DisplayName("§11.9.2 a check names its account, payee and bank")
    void check() {
        Check check = check("Acme Widgets Ltd");

        assertThat(check.payee()).isEqualTo("Acme Widgets Ltd");
        assertThat(new Payment(gbp("10"), T1, null, null, null, check).method()).isEqualTo(check);
        assertThatThrownBy(() -> check(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> check(null)).isInstanceOf(NullPointerException.class).hasMessage("payee");
        assertThatThrownBy(() -> new Check("Bob Jones", "12345678", "000101", "Acme", null, "Bank", "Street",
                "20-00-00"))
                .isInstanceOf(NullPointerException.class).hasMessage("dateWritten");
    }

    @Test
    @DisplayName("§11.9.3 a card has a number, holder and expiry")
    void card() {
        PaymentCard plain = card(null, null);
        PaymentCard credit = card(T1, new CreditAccount(gbp("5000"), gbp("300")));
        PaymentCard debit = card(T1, new DebitAccount(gbp("500")));

        assertThat(plain.account()).isNull();
        assertThat(plain.validFrom()).isNull();
        assertThat(credit.account()).isInstanceOf(CreditAccount.class);
        assertThat(debit.account()).isEqualTo(new DebitAccount(gbp("500")));
        assertThatThrownBy(() -> card(EXPIRY.plusSeconds(1), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentCard("Visa", " ", "MR B JONES", EXPIRY, "address", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentCard("Visa", "4111", "MR B JONES", null, "address", null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("expiryDate");
        assertThatThrownBy(() -> new PaymentCard("Visa", "4111", "MR B JONES", EXPIRY, "address", null, " ", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CreditAccount(gbp("5000"), new Money(new BigDecimal("300"), EUR)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DebitAccount(null))
                .isInstanceOf(NullPointerException.class).hasMessage("dailyWithdrawalLimit");
        assertThatThrownBy(() -> new DebitAccount(gbp("-1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("a card's limits must not be negative");
        assertThatThrownBy(() -> new CreditAccount(gbp("-1"), gbp("300")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("a card's limits must not be negative");
        assertThatThrownBy(() -> new CreditAccount(gbp("5000"), gbp("-1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("a card's limits must not be negative");
        assertThat(new CreditAccount(gbp("0"), gbp("0")).creditLimit()).isEqualTo(gbp("0"));
        assertThat(new DebitAccount(gbp("0")).dailyWithdrawalLimit()).isEqualTo(gbp("0"));
    }
}
