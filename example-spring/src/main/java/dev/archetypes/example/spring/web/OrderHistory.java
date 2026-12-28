package dev.archetypes.example.spring.web;

import dev.archetypes.money.Cash;
import dev.archetypes.money.Check;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.money.PaymentCard;
import dev.archetypes.money.PaymentMethod;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.AcceptRefundEvent;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.AmendPartySummaryEvent;
import dev.archetypes.order.AmendTermsAndConditionsEvent;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.Discount;
import dev.archetypes.order.DiscountEvent;
import dev.archetypes.order.InvoiceEvent;
import dev.archetypes.order.MakePaymentEvent;
import dev.archetypes.order.MakeRefundEvent;
import dev.archetypes.order.MonetaryDiscount;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.partyrelationship.PartySummary;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * An order's audit trail (§9.10) as the back office reads it (Phase 17): one entry per event, in trail order, with its
 * position, its kind and a one-line summary in plain English. Read from {@link Order#events()}, never kept apart.
 */
final class OrderHistory {

    /**
     * One event: its index in the trail, its kind (the library class without "Event"), what it did, its id, and the
     * lines a correction against it can name: a despatch's or delivery's lines, an amended line (even one removed
     * since), or every line for a cancellation; none for other events.
     */
    /** One event; {@code unassessed} lists a receipt's lines not yet assessed (§9.14), and is empty otherwise. */
    record HistoryEntry(int index, String type, String summary, String identifier, List<String> lines,
            List<String> unassessed) {}

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)
            .withZone(ZoneOffset.UTC);

    private OrderHistory() {}

    static List<HistoryEntry> of(Order order) {
        List<HistoryEntry> entries = new ArrayList<>();
        List<OrderEvent> events = order.events();
        for (int i = 0; i < events.size(); i++) {
            OrderEvent event = events.get(i);
            entries.add(new HistoryEntry(i, event.getClass().getSimpleName().replaceFirst("Event$", ""),
                    summary(event), identifier(event), lines(order, event), unassessed(event)));
        }
        return entries;
    }

    private static List<String> lines(Order order, OrderEvent event) {
        Stream<OrderLineIdentifier> ids = Stream.empty();
        if (event instanceof DespatchEvent despatch) {
            ids = despatch.lines().stream().map(DespatchLine::line);
        } else if (event instanceof ReceiptEvent receipt) {
            ids = receipt.lines().stream().map(ReceiptLine::line);
        } else if (event instanceof AmendOrderLineEvent amendment) {
            ids = Stream.of(amendment.target(),
                    amendment.newOrderLine() == null ? null : amendment.newOrderLine().id()).filter(Objects::nonNull);
        } else if (event instanceof CancelEvent) {
            ids = order.lines().stream().map(OrderLine::id);
        }
        return ids.map(OrderLineIdentifier::identifier).distinct().toList();
    }

    private static List<String> unassessed(OrderEvent event) {
        if (event instanceof ReceiptEvent receipt) {
            return receipt.lines().stream().filter(line -> !line.isAssessed())
                    .map(line -> line.line().identifier()).distinct().toList();
        }
        return List.of();
    }

    private static String identifier(OrderEvent event) {
        if (event instanceof DespatchEvent despatch) {
            return despatch.despatchIdentifier();
        }
        if (event instanceof ReceiptEvent receipt) {
            return receipt.deliveryIdentifier();
        }
        if (event instanceof InvoiceEvent invoice) {
            return invoice.invoiceIdentifier();
        }
        return null;
    }

    private static String summary(OrderEvent event) {
        if (event instanceof OpenEvent) {
            return "Opened";
        }
        if (event instanceof CancelEvent cancel) {
            return "Cancelled" + (cancel.reason() == null ? "" : ": " + cancel.reason())
                    + returned(cancel.returnedItems().size());
        }
        if (event instanceof DespatchEvent despatch) {
            int sent = despatch.lines().stream().mapToInt(DespatchLine::numberDespatched).sum();
            int rejected = despatch.lines().stream().mapToInt(line -> line.rejectedItems().size()).sum();
            return "Despatched " + items(sent) + " (" + despatch.despatchIdentifier() + ")" + rejected(rejected);
        }
        if (event instanceof ReceiptEvent receipt) {
            int received = receipt.lines().stream().mapToInt(ReceiptLine::numberReceived).sum();
            int rejected = receipt.lines().stream().mapToInt(line -> line.rejectedItems().size()).sum();
            long assessed = receipt.lines().stream().filter(ReceiptLine::isAssessed).count();
            int all = receipt.lines().size();
            return "Received " + items(received) + " (" + receipt.deliveryIdentifier() + ")" + rejected(rejected)
                    + (assessed == all ? ", assessed" : assessed > 0 ? ", " + assessed + " of " + all
                            + " lines assessed" : "");
        }
        if (event instanceof AcceptPaymentEvent payment) {
            return "Payment of " + money(payment.payment().payment().amount()) + " accepted" + by(payment.payment().payment());
        }
        if (event instanceof MakePaymentEvent payment) {
            return "Payment of " + money(payment.payment().payment().amount()) + " made" + by(payment.payment().payment());
        }
        if (event instanceof MakeRefundEvent refund) {
            return "Refund of " + money(refund.payment().payment().amount()) + " made" + by(refund.payment().payment());
        }
        if (event instanceof AcceptRefundEvent refund) {
            return "Refund of " + money(refund.payment().payment().amount()) + " accepted" + by(refund.payment().payment());
        }
        if (event instanceof InvoiceEvent invoice) {
            return "Invoice " + invoice.invoiceIdentifier() + " for " + money(invoice.payment().payment().amount())
                    + (invoice.payment().payment().dateDue() == null ? ""
                            : ", due " + DAY.format(invoice.payment().payment().dateDue()));
        }
        if (event instanceof DiscountEvent discount) {
            return discount.add()
                    ? discount.discounts().stream().map(OrderHistory::discount).collect(Collectors.joining(", "))
                    : "Discounts withdrawn";
        }
        if (event instanceof AmendOrderLineEvent amendment) {
            return amendment(amendment) + returned(amendment.returnedItems().size());
        }
        if (event instanceof AmendPartySummaryEvent amendment) {
            return party(amendment);
        }
        if (event instanceof AmendTermsAndConditionsEvent terms) {
            return terms.newTermsAndConditions() == null ? "Terms removed" : "Terms set";
        }
        return "Closed";
    }

    /** How a payment was made, e.g. " by card (Visa •••• 4242)"; nothing when it wasn't recorded. */
    private static String by(Payment payment) {
        PaymentMethod method = payment.method();
        if (method instanceof Cash) {
            return " by cash";
        }
        if (method instanceof Check cheque) {
            return " by cheque " + cheque.checkNumber();
        }
        if (method instanceof PaymentCard card) {
            String number = card.cardNumber();
            return " by card (" + card.cardAssociationName() + " •••• "
                    + number.substring(Math.max(0, number.length() - 4)) + ")";
        }
        return "";
    }

    private static String amendment(AmendOrderLineEvent amendment) {
        OrderLine line = amendment.newOrderLine();
        if (line == null) {
            return "Line " + amendment.target().identifier() + " removed";
        }
        String what = line.numberOrdered() + " × " + name(line);
        return amendment.target() == null ? "Line " + line.id().identifier() + " added: " + what
                : "Line " + amendment.target().identifier() + " changed to " + what;
    }

    private static String party(AmendPartySummaryEvent amendment) {
        String role = amendment.line() == null ? capitalised(amendment.role().name())
                : "Line " + amendment.line().identifier() + " receiver";
        PartySummary now = amendment.newReceiver() != null ? amendment.newReceiver().summary()
                : amendment.newSummary();
        return now == null ? role + " removed" : role + " is now " + now.name();
    }

    private static String discount(Discount discount) {
        if (discount instanceof PercentageDiscount percent) {
            return percent.percentage().stripTrailingZeros().toPlainString() + "% off" + reason(percent.reason());
        }
        MonetaryDiscount off = (MonetaryDiscount) discount;
        return money(off.amount()) + " off" + reason(off.reason());
    }

    private static String reason(String reason) {
        return reason == null ? "" : " (" + reason + ")";
    }

    private static String name(OrderLine line) {
        return line.description() == null ? line.productType().identifier() : line.description();
    }

    private static String items(int count) {
        return count + (count == 1 ? " item" : " items");
    }

    private static String rejected(int count) {
        return count == 0 ? "" : ", " + count + " rejected";
    }

    private static String returned(int count) {
        return count == 0 ? "" : ", " + items(count) + " returned";
    }

    private static String capitalised(String constant) {
        String words = constant.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** {@code £12.00}: the currency's symbol and the amount to its minor unit. */
    static String money(Money money) {
        int digits = String.valueOf(money.currency().ratioOfMinorUnitToMajorUnit()).length() - 1;
        return money.currency().symbol() + money.amount().setScale(digits, RoundingMode.HALF_UP).toPlainString();
    }
}
