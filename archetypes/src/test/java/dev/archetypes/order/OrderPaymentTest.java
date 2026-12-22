package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.ZERO_VAT;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.open;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.Cash;
import dev.archetypes.money.Payment;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderPaymentTest {

    private static final Payment TEN = new Payment(gbp("10"), T2, T2, null, null, new Cash());

    @Test
    @DisplayName("§9.20 an order payment may snapshot the accounts it moves money between")
    void snapshots() {
        OrderPayment payment = new OrderPayment(TEN, "Acme sales ledger", "Bob current account");

        assertThat(payment.payment()).isEqualTo(TEN);
        assertThat(payment.toAccount()).isEqualTo("Acme sales ledger");
        assertThat(payment.fromAccount()).isEqualTo("Bob current account");
    }

    @Test
    @DisplayName("§9.20 the snapshots are optional, each on its own")
    void optional() {
        OrderPayment none = new OrderPayment(TEN);
        assertThat(none.toAccount()).isNull();
        assertThat(none.fromAccount()).isNull();
        assertThat(none).isEqualTo(new OrderPayment(TEN, null, null));

        assertThat(new OrderPayment(TEN, "Acme sales ledger", null).fromAccount()).isNull();
        assertThat(new OrderPayment(TEN, null, "Bob current account").toAccount()).isNull();
        assertThat(new OrderPayment(TEN, "Pool", "Pool").toAccount()).isEqualTo("Pool");
    }

    @Test
    @DisplayName("a snapshot, when given, is never blank (the project's rule for optional strings, not §9.20's)")
    void notBlank() {
        assertThatThrownBy(() -> new OrderPayment(TEN, " ", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("toAccount must not be blank");
        assertThatThrownBy(() -> new OrderPayment(TEN, null, ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("fromAccount must not be blank");
        assertThatThrownBy(() -> new OrderPayment(null, "A", "B"))
                .isInstanceOf(NullPointerException.class).hasMessage("payment");
    }

    @Test
    @DisplayName("§9.20 snapshots are kept on the event and don't change the balance")
    void keptOnTheTrail() {
        Order order = open(OrderKind.SALES, new OrderLine(id(1), Fixtures.WIDGET, null, "Widget", null, 4,
                gbp("25"), null, null, List.of(ZERO_VAT), List.of()));
        OrderPayment withSnapshots = new OrderPayment(TEN, "Acme sales ledger", "Bob current account");

        Order paid = order.accept(new AcceptPaymentEvent(Authorization.NONE, null, null, withSnapshots));
        Order paidPlain = order.accept(new AcceptPaymentEvent(Authorization.NONE, null, null, new OrderPayment(TEN)));

        assertThat(paid.balance()).isEqualTo(gbp("90")).isEqualTo(paidPlain.balance());
        assertThat(paid.events().getLast()).isInstanceOfSatisfying(AcceptPaymentEvent.class,
                e -> assertThat(e.payment()).isEqualTo(withSnapshots));
        assertThat(paid.events().getLast()).isNotEqualTo(paidPlain.events().getLast());
    }
}
