package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.web.Requests;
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
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DeliveryReceiver;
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
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * An event for an order's audit trail (§9.10), unsigned but for a discount's date. {@code DESPATCH} takes a despatch
 * identifier and lines; the payment events ({@code ACCEPT_PAYMENT}, {@code MAKE_PAYMENT}, {@code MAKE_REFUND},
 * {@code ACCEPT_REFUND}) an amount and currency, and optionally a line and the invoice they answer; {@code INVOICE}
 * the same plus a due date, numbering itself {@code INV-<n>} if not told; {@code DISCOUNT} its discounts and whether
 * to add them (the default) or withdraw every discount (Phase 17); {@code CANCEL} a reason.
 */
record NewOrderEvent(
        String type, String despatchIdentifier, List<NewDespatchLine> lines, BigDecimal amount, String currency,
        String reason, List<NewDiscount> discounts, Boolean add, LocalDate due, String line,
        String invoiceIdentifier, String target, NewOrder.NewLine newLine, String role, String party, String terms,
        NewPaymentMethod method) {

    static final String TYPES = "OPEN, DESPATCH, ACCEPT_PAYMENT, RECEIPT, CLOSE, CANCEL, DISCOUNT, INVOICE,"
            + " MAKE_PAYMENT, MAKE_REFUND, ACCEPT_REFUND, AMEND_LINE, AMEND_PARTY or AMEND_TERMS";

    record NewDespatchLine(String line, int quantity) {}

    /**
     * How a payment was made (§11.10, Phase 18a): {@code CASH}; {@code CHEQUE} with the cheque's details, written now
     * unless dated; or {@code CARD} with its association, the last four digits of its number, the name on it, its expiry
     * month ({@code YYYY-MM}) and billing address. A card's full number is never taken: the stored number is
     * {@code •••• } and the last four digits.
     */
    record NewPaymentMethod(
            String type, String chequeNumber, String accountName, String accountNumber, String bankName,
            String bankAddress, String bankIdentificationNumber, String payee, Instant dateWritten,
            String association, String last4, String nameOnCard, String expiry, String billingAddress) {

        PaymentMethod toMethod(Instant now) {
            String kind = Requests.required(type, "method type");
            if (kind.equals("CASH")) {
                return new Cash();
            }
            if (kind.equals("CHEQUE")) {
                return new Check(accountName, accountNumber, chequeNumber, payee,
                        dateWritten == null ? now : dateWritten, bankName, bankAddress, bankIdentificationNumber);
            }
            if (kind.equals("CARD")) {
                if (last4 == null || !last4.matches("\\d{4}")) {
                    // the value isn't echoed: it may be a whole card number typed in the wrong place
                    throw new IllegalArgumentException("last4 must be the card number's last four digits");
                }
                refuseCardNumber(association, "association");
                refuseCardNumber(nameOnCard, "nameOnCard");
                return new PaymentCard(association, "•••• " + last4, nameOnCard, endOf(expiry), billingAddress,
                        null, null, null);
            }
            throw new IllegalArgumentException("method type must be CASH, CHEQUE or CARD: " + kind);
        }

        /** Twelve or more digits, alone or split by spaces or dashes: as much of a card number as is never kept. */
        private static final Pattern CARD_NUMBER = Pattern.compile("\\d(?:[ -]?\\d){11,}");

        private static void refuseCardNumber(String value, String field) {
            if (value != null && CARD_NUMBER.matcher(value).find()) {
                // as with last4, the value isn't echoed
                throw new IllegalArgumentException(field + " must not hold a card number: only its last four digits"
                        + " are taken, in last4");
            }
        }

        private static Instant endOf(String expiry) {
            try {
                return YearMonth.parse(Requests.required(expiry, "expiry")).atEndOfMonth().atTime(23, 59, 59)
                        .toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("expiry must be a month, YYYY-MM: " + expiry, e);
            }
        }
    }

    /** A discount (§9.17): {@code PERCENTAGE} with a percentage, or {@code MONETARY} with an amount and currency. */
    record NewDiscount(String kind, BigDecimal percentage, BigDecimal amount, String currency, String reason) {

        Discount toDiscount(CurrencyRegistry currencies) {
            String k = Requests.required(kind, "kind");
            if (k.equals("PERCENTAGE")) {
                return new PercentageDiscount(Requests.required(percentage, "percentage"), reason);
            }
            if (k.equals("MONETARY")) {
                return new MonetaryDiscount(new Money(Requests.required(amount, "amount"),
                        Requests.currency(currencies, currency)), reason);
            }
            throw new IllegalArgumentException("kind must be PERCENTAGE or MONETARY: " + k);
        }
    }

    /**
     * The library event this request asks for on {@code order}. {@code RECEIPT} receives every outstanding line of a
     * purchase order in full (Phase 16).
     */
    OrderEvent toEvent(CurrencyRegistry currencies, Instant now, Order order, PartyManager parties,
            ProductCatalog catalog) {
        Authorization none = Authorization.NONE;
        return switch (String.valueOf(type)) {
            case "OPEN" -> new OpenEvent(none);
            case "DESPATCH" -> new DespatchEvent(none, despatchIdentifier, now, null,
                    (lines == null ? List.<NewDespatchLine>of() : lines).stream()
                            .map(l -> new DespatchLine(new OrderLineIdentifier(Requests.required(l.line(), "line")),
                                    l.quantity(), List.of()))
                            .toList());
            case "ACCEPT_PAYMENT" -> new AcceptPaymentEvent(none, lineId(), invoiceIdentifier, payment(currencies, now));
            case "MAKE_PAYMENT" -> new MakePaymentEvent(none, lineId(), invoiceIdentifier, payment(currencies, now));
            case "MAKE_REFUND" -> new MakeRefundEvent(none, lineId(), invoiceIdentifier, payment(currencies, now));
            case "ACCEPT_REFUND" -> new AcceptRefundEvent(none, lineId(), invoiceIdentifier, payment(currencies, now));
            case "INVOICE" -> new InvoiceEvent(none, lineId(),
                    invoiceIdentifier == null ? "INV-" + (invoices(order) + 1) : invoiceIdentifier,
                    new OrderPayment(new Payment(money(currencies), null, null,
                            due == null ? null : due.atStartOfDay(ZoneOffset.UTC).toInstant(), null, null)),
                    null);
            case "DISCOUNT" -> new DiscountEvent(new Authorization(List.of(), now),
                    (discounts == null ? List.<NewDiscount>of() : discounts).stream()
                            .map(d -> d.toDiscount(currencies)).toList(),
                    add == null || add);
            case "RECEIPT" -> receipt(order, now);
            case "CLOSE" -> new CloseEvent(none);
            case "CANCEL" -> new CancelEvent(none, reason, List.of());
            case "AMEND_LINE" -> amendLine(order, catalog, now);
            case "AMEND_PARTY" -> amendParty(parties);
            case "AMEND_TERMS" -> new AmendTermsAndConditionsEvent(none, reason, terms, null);
            default -> throw new IllegalArgumentException("type must be one of " + TYPES + ": " + type);
        };
    }

    /**
     * A line amendment (§9.14): a target and a new line replace the target, keeping its identifier and history; a new
     * line alone is added with the next numeric identifier the trail hasn't used; a target alone is deleted.
     */
    private AmendOrderLineEvent amendLine(Order order, ProductCatalog catalog, Instant now) {
        if (target == null && newLine == null) {
            throw new IllegalArgumentException("a line amendment needs a target, a new line, or both");
        }
        OrderLineIdentifier targetId = target == null ? null : new OrderLineIdentifier(target);
        OrderLine replacement = newLine == null ? null : NewOrder.line(
                targetId == null ? OrderLineIdentifier.of(nextLineNumber(order)) : targetId, newLine, catalog, now);
        if (replacement != null && targetId != null) {
            // a replaced line keeps what the request can't restate: its receiver always, its expected date and
            // comment only while it is still the same product (#87, #139)
            OrderLine old = order.lines().stream().filter(line -> line.id().equals(targetId)).findFirst().orElse(null);
            if (old != null) {
                boolean same = old.productType().equals(replacement.productType());
                replacement = new OrderLine(replacement.id(), replacement.productType(), replacement.serialNumber(),
                        replacement.description(), same ? old.comment() : null, replacement.numberOrdered(),
                        replacement.unitPrice(), same ? old.expectedDeliveryDate() : null, old.receiver(),
                        replacement.taxes(), replacement.charges());
            }
        }
        return new AmendOrderLineEvent(Authorization.NONE, reason, targetId, replacement, null, List.of());
    }

    /** One more than the highest numeric line identifier the order or its trail has used. */
    private static int nextLineNumber(Order order) {
        Stream<OrderLineIdentifier> amended = order.events().stream()
                .filter(AmendOrderLineEvent.class::isInstance).map(AmendOrderLineEvent.class::cast)
                .flatMap(amendment -> Stream.of(amendment.target(),
                        amendment.newOrderLine() == null ? null : amendment.newOrderLine().id()))
                .filter(Objects::nonNull);
        return Stream.concat(order.lines().stream().map(OrderLine::id), amended)
                .map(OrderLineIdentifier::identifier)
                .filter(id -> id.matches("\\d{1,9}"))
                .mapToInt(Integer::parseInt)
                .max().orElse(0) + 1;
    }

    /** A party amendment (§9.15): the role's new party, summarised as at ordering; none deletes the role's party. */
    private AmendPartySummaryEvent amendParty(PartyManager parties) {
        PartySummaryRoleInOrder amended = PartySummaryRoleInOrder.valueOf(Requests.required(role, "role"));
        PartySummary summary = party == null ? null : NewOrder.summary(parties, party);
        boolean receiver = amended.isReceiver();
        return new AmendPartySummaryEvent(Authorization.NONE, reason, amended,
                line == null ? null : new OrderLineIdentifier(line),
                receiver ? null : summary,
                receiver && summary != null ? new DeliveryReceiver(summary, null) : null, null, null);
    }

    private Money money(CurrencyRegistry currencies) {
        return new Money(Requests.required(amount, "amount"), Requests.currency(currencies, currency));
    }

    private OrderPayment payment(CurrencyRegistry currencies, Instant now) {
        return new OrderPayment(new Payment(money(currencies), null, null, null, null,
                method == null ? null : method.toMethod(now)));
    }

    private OrderLineIdentifier lineId() {
        return line == null ? null : new OrderLineIdentifier(line);
    }

    private static long invoices(Order order) {
        return order.events().stream().filter(InvoiceEvent.class::isInstance).count();
    }

    private static ReceiptEvent receipt(Order order, Instant now) {
        if (order.kind() != OrderKind.PURCHASE) {
            throw new IllegalArgumentException("only a purchase order can be received: " + order.id().identifier());
        }
        List<ReceiptLine> lines = order.lines().stream()
                .filter(line -> order.numberOutstanding(line.id()) > 0)
                .map(line -> new ReceiptLine(line.id(), order.numberOutstanding(line.id()), false, List.of()))
                .toList();
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("purchase order " + order.id().identifier() + " has nothing outstanding");
        }
        return new ReceiptEvent(Authorization.NONE, "delivery-" + UUID.randomUUID(), now, lines);
    }
}
