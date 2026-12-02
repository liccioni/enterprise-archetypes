package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.ZERO_VAT;
import static dev.archetypes.order.Fixtures.eur;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.open;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.money.Cash;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaymentEventTest {

    private static final Authorization NONE = Authorization.NONE;

    /** An open order of {@code kind} totalling £100: one zero-rated line. */
    private static Order hundred(OrderKind kind) {
        return open(kind, new OrderLine(id(1), Fixtures.WIDGET, null, "Widget", null, 4, gbp("25"), null, null,
                List.of(ZERO_VAT), List.of()));
    }

    private static OrderPayment pay(Money amount) {
        return new OrderPayment(new Payment(amount, T2, T2, null, null, new Cash()));
    }

    private static AcceptPaymentEvent acceptPayment(String pounds) {
        return new AcceptPaymentEvent(NONE, null, null, pay(gbp(pounds)));
    }

    private static MakeRefundEvent makeRefund(String pounds) {
        return new MakeRefundEvent(NONE, null, null, pay(gbp(pounds)));
    }

    @Test
    @DisplayName("§9.20 accepting payment reduces the balance")
    void balance() {
        Order order = hundred(OrderKind.SALES);

        assertThat(order.total()).isEqualTo(gbp("100"));
        assertThat(order.amountPaid()).isEqualTo(gbp("0"));
        assertThat(order.balance()).isEqualTo(gbp("100"));
        assertThat(order.accept(acceptPayment("100")).balance()).isEqualTo(gbp("0"));
        assertThat(order.accept(acceptPayment("60")).balance()).isEqualTo(gbp("40"));
        Order overpaid = order.accept(acceptPayment("120"));
        assertThat(overpaid.balance()).isEqualTo(gbp("-20"));
        Order refunded = overpaid.accept(makeRefund("20"));
        assertThat(refunded.amountPaid()).isEqualTo(gbp("100"));
        assertThat(refunded.balance()).isEqualTo(gbp("0"));
    }

    @Test
    @DisplayName("§9.20 a refund can't exceed what was paid")
    void refundBounded() {
        Order order = hundred(OrderKind.SALES);
        assertThatThrownBy(() -> order.accept(makeRefund("1")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        Order paid = order.accept(acceptPayment("100"));
        assertThatThrownBy(() -> paid.accept(makeRefund("150")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThat(paid.accept(makeRefund("100")).amountPaid()).isEqualTo(gbp("0"));
        assertThatThrownBy(() -> paid.accept(new MakeRefundEvent(NONE, null, null, pay(eur("10")))))
                .isInstanceOf(IllegalArgumentException.class);
        Order closed = paid.accept(new CloseEvent(NONE));
        assertThatThrownBy(() -> closed.accept(acceptPayment("1"))).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> closed.accept(new InvoiceEvent(NONE, null, "INV-9", pay(gbp("1")), null)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    @DisplayName("§9.20 an invoice asks for payment but isn't one")
    void invoice() {
        Order order = hundred(OrderKind.SALES)
                .accept(new DespatchEvent(NONE, "D-1", T2, null, List.of(new DespatchLine(id(1), 4, List.of()))));
        Order invoiced = order.accept(new InvoiceEvent(NONE, null, "INV-1", pay(gbp("100")), "D-1"));

        assertThat(invoiced.amountInvoiced()).isEqualTo(gbp("100"));
        assertThat(invoiced.amountPaid()).isEqualTo(gbp("0"));
        assertThat(invoiced.balance()).isEqualTo(gbp("100"));
        assertThat(((InvoiceEvent) invoiced.events().getLast()).despatchIdentifier()).isEqualTo("D-1");
        assertThat(hundred(OrderKind.PURCHASE).accept(new InvoiceEvent(NONE, null, "V-77", pay(gbp("100")), null))
                .amountInvoiced()).isEqualTo(gbp("100"));
        assertThatThrownBy(() -> new InvoiceEvent(NONE, null, null, pay(gbp("100")), null))
                .isInstanceOf(NullPointerException.class).hasMessage("invoiceIdentifier");
    }

    @Test
    @DisplayName("§9.20 payments match invoices by identifier and may name a line")
    void invoiceAndLine() {
        Order order = hundred(OrderKind.SALES).accept(new InvoiceEvent(NONE, null, "INV-1", pay(gbp("100")), null));
        Order paid = order.accept(new AcceptPaymentEvent(NONE, id(1), "INV-1", pay(gbp("25"))));

        PaymentEvent recorded = (PaymentEvent) paid.events().getLast();
        assertThat(recorded.line()).isEqualTo(id(1));
        assertThat(recorded.invoiceIdentifier()).isEqualTo("INV-1");
        assertThat(recorded.payment().payment().amount()).isEqualTo(gbp("25"));
        assertThat(paid.balance()).isEqualTo(gbp("75"));
        assertThatThrownBy(() -> order.accept(new AcceptPaymentEvent(NONE, id(9), "INV-1", pay(gbp("25")))))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(hundred(OrderKind.SALES).accept(new AcceptPaymentEvent(NONE, null, "INV-0", pay(gbp("10"))))
                .amountPaid()).isEqualTo(gbp("10"));
    }

    @Test
    @DisplayName("§9.20 who pays depends on the order's kind")
    void whoPays() {
        Order sales = hundred(OrderKind.SALES);
        Order purchase = hundred(OrderKind.PURCHASE);

        assertThatThrownBy(() -> sales.accept(new MakePaymentEvent(NONE, null, null, pay(gbp("10")))))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> sales.accept(new AcceptRefundEvent(NONE, null, null, pay(gbp("10")))))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> purchase.accept(acceptPayment("10")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> purchase.accept(makeRefund("10")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");

        assertThat(purchase.accept(new MakePaymentEvent(NONE, null, null, pay(gbp("100")))).balance())
                .isEqualTo(gbp("0"));
        assertThat(purchase.accept(new MakePaymentEvent(NONE, null, null, pay(gbp("60")))).balance())
                .isEqualTo(gbp("40"));
        Order overpaid = purchase.accept(new MakePaymentEvent(NONE, null, null, pay(gbp("120"))));
        assertThat(overpaid.balance()).isEqualTo(gbp("-20"));
        assertThat(overpaid.accept(new AcceptRefundEvent(NONE, null, null, pay(gbp("20")))).balance())
                .isEqualTo(gbp("0"));
    }

    @Test
    @DisplayName("§9.12 refunds may follow a cancellation")
    void refundsAfterCancellation() {
        Order cancelled = hundred(OrderKind.SALES)
                .accept(acceptPayment("100"))
                .accept(new CancelEvent(NONE, "customer changed mind", List.of()));
        Order refunded = cancelled.accept(makeRefund("100"));
        Order closed = hundred(OrderKind.SALES).accept(new CloseEvent(NONE));

        assertThat(cancelled.balance()).isEqualTo(gbp("0"));
        assertThat(refunded.balance()).isEqualTo(refunded.total());
        assertThat(refunded.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThatThrownBy(() -> cancelled.accept(acceptPayment("10")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> cancelled.accept(new InvoiceEvent(NONE, null, "INV-1", pay(gbp("1")), null)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> closed.accept(makeRefund("10")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> Fixtures.ready(OrderKind.SALES, Fixtures.line(1, 1, "10"))
                .accept(acceptPayment("10")))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
    }

    @Test
    @DisplayName("§9.3 a payment is in the order's currency")
    void currency() {
        Order order = hundred(OrderKind.SALES);

        assertThatThrownBy(() -> order.accept(new AcceptPaymentEvent(NONE, null, null, pay(eur("10")))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order.accept(new InvoiceEvent(NONE, null, "INV-1", pay(eur("10")), null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order.accept(acceptPayment("0"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderPayment(null))
                .isInstanceOf(NullPointerException.class).hasMessage("payment");
    }
}
