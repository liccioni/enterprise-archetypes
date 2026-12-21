package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.T3;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.open;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DeliveryTest {

    private static final Authorization NONE = Authorization.NONE;

    private static DespatchEvent despatch(String despatchId, int number) {
        return new DespatchEvent(NONE, despatchId, T2, null, List.of(new DespatchLine(id(1), number, List.of())));
    }

    private static ReceiptEvent receipt(String deliveryId, int number, List<RejectedItem> rejected) {
        return new ReceiptEvent(NONE, deliveryId, T2, List.of(new ReceiptLine(id(1), number, false, rejected)));
    }

    @Test
    @DisplayName("§9.18 a sales order despatches against its lines")
    void despatch() {
        Order order = open(OrderKind.SALES, line(1, 5, "10"));
        Order partly = order.accept(despatch("D-1", 3));
        Order fully = partly.accept(despatch("D-2", 2));

        assertThat(order.numberDespatched(id(1))).isZero();
        assertThat(order.numberOutstanding(id(1))).isEqualTo(5);
        assertThat(partly.numberDespatched(id(1))).isEqualTo(3);
        assertThat(partly.numberOutstanding(id(1))).isEqualTo(2);
        assertThat(fully.numberDespatched(id(1))).isEqualTo(5);
        assertThat(fully.numberOutstanding(id(1))).isZero();
        assertThatThrownBy(() -> order.accept(new DespatchEvent(NONE, "D-1", T2, null,
                List.of(new DespatchLine(id(9), 1, List.of())))))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> order.numberOutstanding(id(9))).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.19 a purchase order receives and assesses")
    void receipt() {
        Order order = open(OrderKind.PURCHASE, line(1, 10, "10"));
        Order received = order.accept(receipt("R-1", 10,
                List.of(new RejectedItem("damaged"), new RejectedItem("wrong colour"))));
        Order assessed = received.markAssessed("R-1", id(1));

        assertThat(received.numberReceived(id(1))).isEqualTo(10);
        assertThat(received.numberAccepted(id(1))).isEqualTo(8);
        assertThat(received.numberOutstanding(id(1))).isEqualTo(2);
        ReceiptLine before = ((ReceiptEvent) received.events().getLast()).lines().getFirst();
        ReceiptLine after = ((ReceiptEvent) assessed.events().getLast()).lines().getFirst();
        assertThat(before.isAssessed()).isFalse();
        assertThat(after.isAssessed()).isTrue();
        assertThat(after.numberAccepted()).isEqualTo(8);
        assertThat(assessed.events()).hasSameSizeAs(received.events());
        assertThatThrownBy(() -> received.markAssessed("R-9", id(1))).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> new ReceiptLine(id(1), 1, false, List.of(new RejectedItem(null),
                new RejectedItem(null))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.18 rejections are recorded on the despatch they came in")
    void rejectionsOnDespatch() {
        Order closed = open(OrderKind.SALES, line(1, 5, "10"))
                .accept(despatch("D-1", 5))
                .accept(new CloseEvent(NONE));
        Order rejected = closed.rejectItems("D-1", id(1), List.of(new RejectedItem("broken")));

        DespatchLine line = ((DespatchEvent) rejected.events().get(1)).lines().getFirst();
        assertThat(line.rejectedItems()).containsExactly(new RejectedItem("broken"));
        assertThat(rejected.status()).isEqualTo(OrderStatus.CLOSED);
        assertThat(rejected.events()).hasSameSizeAs(closed.events());
        assertThatThrownBy(() -> closed.rejectItems("D-9", id(1), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> closed.rejectItems("D-1", id(2), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> closed.rejectItems("D-1", id(1), java.util.Collections.nCopies(6,
                new RejectedItem(null))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> closed.rejectItems("D-1", id(1), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> closed.accept(despatch("D-2", 1))).isInstanceOf(RuleViolationException.class);
    }

    @Test
    @DisplayName("§9.19 a receipt has lines, each for a different order line")
    void receiptLines() {
        ReceiptLine one = new ReceiptLine(id(1), 1, false, List.of());

        assertThatThrownBy(() -> new ReceiptEvent(NONE, "R-1", T2, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.19 a receipt has at least one line");
        assertThatThrownBy(() -> new ReceiptEvent(NONE, "R-1", T2, List.of(one,
                new ReceiptLine(id(1), 2, false, List.of()))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.19 order line received twice in one delivery: 1");
    }

    @Test
    @DisplayName("§9.19 updating one line of a delivery leaves its other lines alone")
    void updateOneReceiptLine() {
        Order received = open(OrderKind.PURCHASE, line(1, 5, "10"), line(2, 5, "10"), line(3, 5, "10"))
                .accept(new ReceiptEvent(NONE, "R-1", T2, List.of(new ReceiptLine(id(1), 5, false, List.of()),
                        new ReceiptLine(id(2), 5, false, List.of()))));
        Order assessed = received.markAssessed("R-1", id(2));
        Order rejected = assessed.rejectItems("R-1", id(1), List.of(new RejectedItem("damaged")));

        List<ReceiptLine> lines = ((ReceiptEvent) rejected.events().getLast()).lines();
        assertThat(lines).containsExactly(new ReceiptLine(id(1), 5, false, List.of(new RejectedItem("damaged"))),
                new ReceiptLine(id(2), 5, true, List.of()));
        assertThatThrownBy(() -> received.markAssessed("R-1", id(3)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("delivery R-1 has no line 3");
        assertThatThrownBy(() -> received.rejectItems("R-1", id(3), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("delivery R-1 has no line 3");
    }

    @Test
    @DisplayName("§9.18 rejecting from one line of a despatch leaves its other lines alone")
    void updateOneDespatchLine() {
        Order despatched = open(OrderKind.SALES, line(1, 5, "10"), line(2, 5, "10"))
                .accept(new DespatchEvent(NONE, "D-1", T2, null, List.of(new DespatchLine(id(1), 5, List.of()),
                        new DespatchLine(id(2), 5, List.of()))));
        Order rejected = despatched.rejectItems("D-1", id(2), List.of(new RejectedItem("broken")));

        assertThat(((DespatchEvent) rejected.events().getLast()).lines()).containsExactly(
                new DespatchLine(id(1), 5, List.of()), new DespatchLine(id(2), 5, List.of(new RejectedItem("broken"))));
    }

    @Test
    @DisplayName("§9.19 rejections on a purchase order reduce the number accepted")
    void rejectionsOnReceipt() {
        Order received = open(OrderKind.PURCHASE, line(1, 10, "10")).accept(receipt("R-1", 10, List.of()));
        Order rejected = received.rejectItems("R-1", id(1), List.of(new RejectedItem("damaged")));

        assertThat(rejected.numberAccepted(id(1))).isEqualTo(9);
        assertThat(rejected.numberOutstanding(id(1))).isEqualTo(1);
    }

    @Test
    @DisplayName("§9.18 despatch is for sales orders, receipt for purchase orders")
    void kinds() {
        Order purchase = open(OrderKind.PURCHASE, line(1, 5, "10"));
        Order sales = open(OrderKind.SALES, line(1, 5, "10"));
        Order initializing = Fixtures.ready(OrderKind.SALES, line(1, 5, "10"));

        assertThatThrownBy(() -> purchase.accept(despatch("D-1", 1)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.18");
        assertThatThrownBy(() -> sales.accept(receipt("R-1", 1, List.of())))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.19");
        assertThatThrownBy(() -> initializing.accept(despatch("D-1", 1)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.18");
        assertThatThrownBy(() -> sales.accept(new CancelEvent(NONE, null, List.of())).accept(despatch("D-1", 1)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    @DisplayName("§9.19 over-delivery is recorded, not refused")
    void overDelivery() {
        Order received = open(OrderKind.PURCHASE, line(1, 10, "10")).accept(receipt("R-1", 12, List.of()));

        assertThat(received.numberReceived(id(1))).isEqualTo(12);
        assertThat(received.numberOutstanding(id(1))).isZero();
    }

    @Test
    @DisplayName("§9.18 despatch and delivery identifiers are unique and lines despatch something")
    void identifiersAndCounts() {
        Order despatched = open(OrderKind.SALES, line(1, 5, "10")).accept(despatch("D-1", 1));
        Order received = open(OrderKind.PURCHASE, line(1, 5, "10")).accept(receipt("R-1", 1, List.of()));

        assertThatThrownBy(() -> despatched.accept(despatch("D-1", 1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> received.accept(receipt("R-1", 1, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DespatchLine(id(1), 0, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReceiptLine(id(1), 0, false, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DespatchEvent(NONE, "D-2", T3, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DespatchEvent(NONE, "D-2", T3, null, List.of(
                new DespatchLine(id(1), 1, List.of()), new DespatchLine(id(1), 1, List.of()))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReceiptEvent(NONE, " ", T3, List.of(new ReceiptLine(id(1), 1, false,
                List.of()))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
