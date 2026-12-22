package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.open;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReturnedItemsTest {

    private static final Authorization NONE = Authorization.NONE;
    private static final ReturnedItem UNWANTED = new ReturnedItem(id(1), "unwanted");
    private static final ReturnedItem SURPLUS = new ReturnedItem(id(1), "surplus");

    private static Order cancelledPurchase(List<ReturnedItem> returned) {
        return open(OrderKind.PURCHASE, line(1, 5, "10"), line(2, 5, "10"))
                .accept(new ReceiptEvent(NONE, "R-1", T2, List.of(new ReceiptLine(id(1), 5, false, List.of()))))
                .accept(new CancelEvent(NONE, "supplier closing", returned));
    }

    private static <E extends OrderEvent> E only(Order order, Class<E> type) {
        return order.events().stream().filter(type::isInstance).map(type::cast).reduce((a, b) -> {
            throw new AssertionError("more than one " + type.getSimpleName());
        }).orElseThrow();
    }

    @Test
    @DisplayName("§9.25.4 items received are added to the cancellation after it, keeping those it had")
    void returnsAddedToCancellation() {
        Order cancelled = cancelledPurchase(List.of(UNWANTED));
        CancelEvent cancel = only(cancelled, CancelEvent.class);

        Order returned = cancelled.returnItems(cancel, List.of(new ReturnedItem(id(1), null),
                new ReturnedItem(id(2), "never opened")));

        assertThat(only(returned, CancelEvent.class).returnedItems()).containsExactly(UNWANTED,
                new ReturnedItem(id(1), null), new ReturnedItem(id(2), "never opened"));
        assertThat(only(returned, CancelEvent.class).reason()).isEqualTo("supplier closing");
        assertThat(returned.events()).hasSameSizeAs(cancelled.events());
        assertThat(returned.events().indexOf(only(returned, CancelEvent.class)))
                .isEqualTo(cancelled.events().indexOf(cancel));
        assertThat(cancel.returnedItems()).containsExactly(UNWANTED);
    }

    @Test
    @DisplayName("§9.28.5 a sales order's returned surplus is added to the amendment, in any later status")
    void returnsAddedToAmendmentOnceClosed() {
        Order order = open(OrderKind.SALES, line(1, 10, "10"), line(2, 1, "10"));
        Order closed = order
                .accept(new DespatchEvent(NONE, "D-1", T2, null, List.of(new DespatchLine(id(1), 10, List.of()))))
                .accept(new AmendOrderLineEvent(NONE, "fewer", id(1),
                        order.line(id(1)).orElseThrow().withNumberOrdered(6), null, List.of()))
                .accept(new CloseEvent(NONE));
        AmendOrderLineEvent amend = only(closed, AmendOrderLineEvent.class);

        Order returned = closed.returnItems(amend, List.of(SURPLUS, SURPLUS));

        AmendOrderLineEvent after = only(returned, AmendOrderLineEvent.class);
        assertThat(after.returnedItems()).containsExactly(SURPLUS, SURPLUS);
        assertThat(after.originalOrderLine()).isEqualTo(amend.originalOrderLine());
        assertThat(after.newOrderLine()).isEqualTo(amend.newOrderLine());
        assertThat(returned.status()).isEqualTo(OrderStatus.CLOSED);
        assertThat(returned.numberDespatched(id(1))).isEqualTo(closed.numberDespatched(id(1)));
        assertThat(returned.numberOutstanding(id(1))).isEqualTo(closed.numberOutstanding(id(1)));
        assertThat(returned.balance()).isEqualTo(closed.balance());
        assertThat(returned.lines()).isEqualTo(closed.lines());
    }

    @Test
    @DisplayName("§9.14 a line the amendment deleted or replaced still takes returns")
    void returnsOnDeletedLine() {
        Order order = open(OrderKind.PURCHASE, line(1, 5, "10"), line(2, 5, "10"), line(3, 5, "10"))
                .accept(new AmendOrderLineEvent(NONE, null, id(1), null, null, List.of()))
                .accept(new AmendOrderLineEvent(NONE, null, id(2), line(4, 5, "10"), null, List.of()));
        List<AmendOrderLineEvent> amendments = order.events().stream()
                .filter(AmendOrderLineEvent.class::isInstance).map(AmendOrderLineEvent.class::cast).toList();

        Order deleted = order.returnItems(amendments.get(0), List.of(UNWANTED));
        Order replaced = order.returnItems(amendments.get(1), List.of(new ReturnedItem(id(2), null),
                new ReturnedItem(id(3), null)));

        assertThat(((AmendOrderLineEvent) deleted.events().get(1)).returnedItems()).containsExactly(UNWANTED);
        assertThat(((AmendOrderLineEvent) replaced.events().get(2)).returnedItems())
                .containsExactly(new ReturnedItem(id(2), null), new ReturnedItem(id(3), null));
        assertThat(((AmendOrderLineEvent) order.returnItems(amendments.get(1), List.of(UNWANTED)).events().get(2))
                .returnedItems()).containsExactly(UNWANTED);
    }

    @Test
    @DisplayName("§9.14 a line added and later deleted still takes returns")
    void returnsOnLineAddedThenDeleted() {
        Order order = open(OrderKind.SALES, line(1, 5, "10"))
                .accept(new AmendOrderLineEvent(NONE, null, null, line(5, 3, "10"), null, List.of()))
                .accept(new AmendOrderLineEvent(NONE, null, id(5), null, null, List.of()));
        AmendOrderLineEvent added = (AmendOrderLineEvent) order.events().get(1);
        ReturnedItem back = new ReturnedItem(id(5), "surplus");

        Order returned = order.returnItems(added, List.of(back));

        assertThat(((AmendOrderLineEvent) returned.events().get(1)).returnedItems()).containsExactly(back);
        assertThat(returned.lines()).extracting(OrderLine::id).containsExactly(id(1));
    }

    @Test
    @DisplayName("§9.12 §9.14 a cancellation or amendment not in the trail, no items or an unknown line is refused")
    void refusals() {
        Order cancelled = cancelledPurchase(List.of());
        CancelEvent cancel = only(cancelled, CancelEvent.class);
        AmendOrderLineEvent amend = new AmendOrderLineEvent(NONE, null, id(1), line(1, 2, "10"), null, List.of());
        Order amended = open(OrderKind.SALES, line(1, 5, "10")).accept(amend);

        assertThatThrownBy(() -> cancelled.returnItems(new CancelEvent(NONE, "other", List.of()), List.of(UNWANTED)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageStartingWith("order " + cancelled.id().identifier() + " has no such cancellation");
        assertThatThrownBy(() -> amended.returnItems(amend, List.of(SURPLUS)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageStartingWith("order " + amended.id().identifier() + " has no such amendment");
        assertThatThrownBy(() -> cancelled.returnItems(cancel, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.12 returnItems needs at least one returned item");
        AmendOrderLineEvent accepted = only(amended, AmendOrderLineEvent.class);
        assertThatThrownBy(() -> amended.returnItems(accepted, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.14 returnItems needs at least one returned item");
        assertThatThrownBy(() -> cancelled.returnItems(cancel, List.of(new ReturnedItem(id(9), null))))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("order " + cancelled.id().identifier() + " has no line 9");
        assertThatThrownBy(() -> amended.returnItems(accepted, List.of(new ReturnedItem(id(9), null))))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("order " + amended.id().identifier() + " has no line 9");
        assertThatThrownBy(() -> cancelled.returnItems((CancelEvent) null, List.of(UNWANTED)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("cancellation");
        assertThatThrownBy(() -> amended.returnItems((AmendOrderLineEvent) null, List.of(SURPLUS)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("amendment");
        assertThatThrownBy(() -> cancelled.returnItems(cancel, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("returnedItems");
        assertThat(only(cancelled, CancelEvent.class).returnedItems()).isEmpty();
    }
}
