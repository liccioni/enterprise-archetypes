package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.InMemoryProductCatalog;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What a replacement line keeps of the line it replaces (#87, #139). */
class LineAmendmentTest {

    private static final Instant NOW = Instant.parse("2027-01-02T10:00:00Z");
    private static final Instant DUE = Instant.parse("2027-02-01T00:00:00Z");
    private static final DeliveryReceiver CAROL = new DeliveryReceiver(
            new PartySummary(null, null, "Carol", "1 Mill Road", null, null), null);

    private static final Currency GBP = Currency.iso("GBP", "£", "p");
    private static final TaxOnLine VAT = new TaxOnLine("VAT", BigDecimal.ZERO, null);
    private final ProductCatalog catalog = new InMemoryProductCatalog();
    private final Order order;

    LineAmendmentTest() {
        for (String id : List.of("gizmo", "gadget")) {
            catalog.addProductType(new ProductType(new ProductIdentifier(id), id, null, null, null,
                    List.of(new Price(new Money(BigDecimal.TEN, GBP)))));
        }
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), new ProductIdentifier("gizmo"), null, "gizmo",
                "leave at the back", 3, new Money(BigDecimal.TEN, GBP), DUE, CAROL,
                List.of(VAT), List.of());
        order = Order.salesOrder(OrderIdentifier.random(), NOW, null).withLine(line);
    }

    private OrderLine replacementWith(String product) {
        NewOrderEvent amendment = new NewOrderEvent("AMEND_LINE", null, null, null, null, null, null, null, null,
                null, null, "1", new NewOrder.NewLine(product, 1, List.of(new NewOrder.NewTax("VAT", BigDecimal.ZERO))), null, null, null, null);
        return ((AmendOrderLineEvent) amendment.toEvent(null, NOW, order, null, catalog)).newOrderLine();
    }

    @Test
    void theSameProductKeepsTheReceiverDateAndComment() {
        OrderLine replacement = replacementWith("gizmo");
        assertThat(replacement.receiver()).isEqualTo(CAROL);
        assertThat(replacement.expectedDeliveryDate()).isEqualTo(DUE);
        assertThat(replacement.comment()).isEqualTo("leave at the back");
    }

    @Test
    void anotherProductKeepsOnlyTheReceiver() {
        OrderLine replacement = replacementWith("gadget");
        assertThat(replacement.receiver()).isEqualTo(CAROL);
        assertThat(replacement.expectedDeliveryDate()).isNull();
        assertThat(replacement.comment()).isNull();
    }
}
