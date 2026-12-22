package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.RuleViolationException;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A request from a buyer to a seller for goods, with the events that have happened to it (§9.3–9.4).
 *
 * <p>The book's PurchaseOrder and SalesOrder subclasses become {@link OrderKind}: they differ only in three optional
 * fields and in which events they accept. The status isn't stored but derived from the lifecycle events in the
 * trail. While INITIALIZING the order is assembled with the {@code with...} editors; once open it changes only by
 * {@link #accept(OrderEvent) accepting} events, each of which returns a new order with the event appended. The
 * canonical constructor checks the order's own shape (identifiers, currency, kind-specific fields) but not that the
 * trail is a sequence {@code accept} would allow.
 *
 * <p>Totals are unrounded; callers round. Equality and hash code use {@link #id()} only.
 *
 * @param id unique identifier
 * @param kind purchase or sales
 * @param dateCreated when the order was created
 * @param salesChannel e.g. {@code web}; nullable
 * @param termsAndConditions nullable
 * @param parties the summaries playing VENDOR, SALES_AGENT, PAYMENT_RECEIVER, ORDER_INITIATOR and PURCHASER; the
 *     receiver roles live in {@code orderReceiver} and on the lines
 * @param orderReceiver who receives lines that have no receiver of their own; nullable
 * @param lines the order lines
 * @param charges charges on the order as a whole
 * @param dateSent when a purchase order was sent; nullable, and only on a purchase order
 * @param datePurchaseOrderReceived when the customer's purchase order arrived; nullable, and only on a sales order
 * @param customerPurchaseOrderReference the customer's own reference; nullable, and only on a sales order
 * @param events the audit trail, oldest first
 */
public record Order(
        OrderIdentifier id,
        OrderKind kind,
        Instant dateCreated,
        String salesChannel,
        String termsAndConditions,
        Map<PartySummaryRoleInOrder, PartySummary> parties,
        DeliveryReceiver orderReceiver,
        List<OrderLine> lines,
        List<ChargeLine> charges,
        Instant dateSent,
        Instant datePurchaseOrderReceived,
        String customerPurchaseOrderReference,
        List<OrderEvent> events) {

    public Order {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(dateCreated, "dateCreated");
        Preconditions.requireNullOrNonBlank(salesChannel, "salesChannel");
        Preconditions.requireNullOrNonBlank(termsAndConditions, "termsAndConditions");
        parties = Map.copyOf(Objects.requireNonNull(parties, "parties"));
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        charges = List.copyOf(Objects.requireNonNull(charges, "charges"));
        Preconditions.requireNullOrNonBlank(customerPurchaseOrderReference, "customerPurchaseOrderReference");
        events = List.copyOf(Objects.requireNonNull(events, "events"));
        for (PartySummaryRoleInOrder role : parties.keySet()) {
            if (role.isReceiver()) {
                throw new IllegalArgumentException("§9.7 " + role + " is a delivery receiver, not a party entry");
            }
        }
        if (kind == OrderKind.PURCHASE
                && (datePurchaseOrderReceived != null || customerPurchaseOrderReference != null)) {
            throw new IllegalArgumentException("§9.4 only a sales order records the customer's purchase order");
        }
        if (kind == OrderKind.SALES && dateSent != null) {
            throw new IllegalArgumentException("§9.4 only a purchase order records dateSent");
        }
        requireUniqueLineIdentifiers(lines, charges);
        requireOneCurrency(lines, charges, events);
    }

    /** A new, empty purchase order. */
    public static Order purchaseOrder(OrderIdentifier id, Instant dateCreated, String salesChannel) {
        return empty(id, OrderKind.PURCHASE, dateCreated, salesChannel);
    }

    /** A new, empty sales order. */
    public static Order salesOrder(OrderIdentifier id, Instant dateCreated, String salesChannel) {
        return empty(id, OrderKind.SALES, dateCreated, salesChannel);
    }

    private static Order empty(OrderIdentifier id, OrderKind kind, Instant dateCreated, String salesChannel) {
        return new Order(id, kind, dateCreated, salesChannel, null, Map.of(), null, List.of(), List.of(), null, null,
                null, List.of());
    }

    // ---- status and queries ----

    /** Derived from the lifecycle events in the trail (§9.12). */
    public OrderStatus status() {
        OrderStatus status = OrderStatus.INITIALIZING;
        for (OrderEvent event : events) {
            switch (event) {
                case OpenEvent open -> status = OrderStatus.OPEN;
                case CloseEvent close -> status = OrderStatus.CLOSED;
                case CancelEvent cancel -> status = OrderStatus.CANCELLED;
                default -> {}
            }
        }
        return status;
    }

    /** The line with this identifier, if the order has one. */
    public Optional<OrderLine> line(OrderLineIdentifier lineId) {
        Objects.requireNonNull(lineId, "lineId");
        return lines.stream().filter(line -> line.id().equals(lineId)).findFirst();
    }

    /**
     * The lines with their taxes and charges, plus the order's charges and their taxes; unrounded.
     *
     * @throws IllegalStateException if the order has no lines or charges yet, so no currency
     */
    public Money total() {
        Money total = zero();
        for (OrderLine line : lines) {
            total = total.add(line.total());
        }
        for (ChargeLine charge : charges) {
            total = total.add(charge.total());
        }
        return total;
    }

    /**
     * Every role {@code party} plays in this order, in {@link PartySummaryRoleInOrder} order, receivers on the order
     * and its lines included; matched by the summaries' identifiers, so a summary without one matches no party
     * (§9.6).
     */
    public Set<PartySummaryRoleInOrder> rolesOf(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        Set<PartySummaryRoleInOrder> roles = EnumSet.noneOf(PartySummaryRoleInOrder.class);
        parties.forEach((role, summary) -> {
            if (party.equals(summary.identifier())) {
                roles.add(role);
            }
        });
        if (orderReceiver != null && party.equals(orderReceiver.summary().identifier())) {
            roles.add(PartySummaryRoleInOrder.ORDER_RECEIVER);
        }
        for (OrderLine line : lines) {
            if (line.receiver() != null && party.equals(line.receiver().summary().identifier())) {
                roles.add(PartySummaryRoleInOrder.ORDER_LINE_RECEIVER);
            }
        }
        return Collections.unmodifiableSet(roles);
    }

    /**
     * The discounts in force (§9.17): those of the discount event with the most recent {@code dateAuthorized}, or
     * none if that event withdraws them or there is none.
     */
    public List<Discount> discounts() {
        DiscountEvent inForce = null;
        for (OrderEvent event : events) {
            if (event instanceof DiscountEvent discount && (inForce == null
                    || !discount.authorization().dateAuthorized().isBefore(inForce.authorization().dateAuthorized()))) {
                inForce = discount;
            }
        }
        return inForce == null || !inForce.add() ? List.of() : inForce.discounts();
    }

    /** The {@link #total()} with the discounts in force applied in turn; unrounded (§9.17). */
    public Money discountedTotal() {
        Money total = total();
        for (Discount discount : discounts()) {
            total = discount.apply(total);
        }
        return total;
    }

    // ---- assembly while INITIALIZING (§9.13) ----

    /** A copy with {@code line} added at the end. */
    public Order withLine(OrderLine line) {
        Objects.requireNonNull(line, "line");
        requireInitializing();
        List<OrderLine> changed = new ArrayList<>(lines);
        changed.add(line);
        return with(parties, orderReceiver, changed, charges, termsAndConditions, events);
    }

    /** @throws NoSuchElementException if the order has no such line */
    public Order withoutLine(OrderLineIdentifier lineId) {
        requireInitializing();
        OrderLine line = requireLine(lineId);
        List<OrderLine> changed = new ArrayList<>(lines);
        changed.remove(line);
        return with(parties, orderReceiver, changed, charges, termsAndConditions, events);
    }

    /** A copy with {@code charge} added to the order's own charges. */
    public Order withChargeLine(ChargeLine charge) {
        Objects.requireNonNull(charge, "charge");
        requireInitializing();
        List<ChargeLine> changed = new ArrayList<>(charges);
        changed.add(charge);
        return with(parties, orderReceiver, lines, changed, termsAndConditions, events);
    }

    /**
     * A copy with {@code summary} playing {@code role}, replacing any summary already playing it.
     *
     * @throws IllegalArgumentException for a receiver role; use {@link #withOrderReceiver} or the line's receiver
     */
    public Order withParty(PartySummaryRoleInOrder role, PartySummary summary) {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(summary, "summary");
        requireInitializing();
        Map<PartySummaryRoleInOrder, PartySummary> changed = new EnumMap<>(PartySummaryRoleInOrder.class);
        changed.putAll(parties);
        changed.put(role, summary);
        return with(changed, orderReceiver, lines, charges, termsAndConditions, events);
    }

    /** A copy with {@code receiver} receiving the lines that have no receiver of their own; nullable to remove. */
    public Order withOrderReceiver(DeliveryReceiver receiver) {
        requireInitializing();
        return with(parties, receiver, lines, charges, termsAndConditions, events);
    }

    /** A copy with these terms; nullable to remove them. */
    public Order withTermsAndConditions(String terms) {
        requireInitializing();
        return with(parties, orderReceiver, lines, charges, terms, events);
    }

    // ---- events ----

    /**
     * Returns the order after {@code event}: the event appended to the trail and any change it makes applied.
     *
     * @throws RuleViolationException if the order's kind or status doesn't accept the event, or the result would
     *     break one of the book's rules; this order is unchanged
     * @throws NoSuchElementException if the event names a line the order lacks
     */
    public Order accept(OrderEvent event) {
        Objects.requireNonNull(event, "event");
        return switch (event) {
            case OpenEvent open -> acceptOpen(open);
            case CloseEvent close -> {
                requireStatus("§9.12", "closed", OrderStatus.OPEN);
                yield appended(close);
            }
            case CancelEvent cancel -> {
                requireStatus("§9.12", "cancelled", OrderStatus.OPEN);
                cancel.returnedItems().forEach(item -> requireLine(item.line()));
                yield appended(cancel);
            }
            case AmendOrderLineEvent amend -> acceptAmendOrderLine(amend);
            case AmendPartySummaryEvent amend -> acceptAmendPartySummary(amend);
            case AmendTermsAndConditionsEvent amend -> {
                requireStatus("§9.13", "amended", OrderStatus.OPEN);
                yield with(parties, orderReceiver, lines, charges, amend.newTermsAndConditions(), events)
                        .appended(amend.withOld(termsAndConditions));
            }
            case DespatchEvent despatch -> {
                requireKind("§9.18", "despatches goods", OrderKind.SALES);
                requireStatus("§9.18", "despatched", OrderStatus.OPEN);
                despatch.lines().forEach(line -> requireLine(line.line()));
                if (despatch(despatch.despatchIdentifier()).isPresent()) {
                    throw new IllegalArgumentException("§9.18 despatch identifier already used: "
                            + despatch.despatchIdentifier());
                }
                yield appended(despatch);
            }
            case ReceiptEvent receipt -> {
                requireKind("§9.19", "receives goods", OrderKind.PURCHASE);
                requireStatus("§9.19", "received against", OrderStatus.OPEN);
                receipt.lines().forEach(line -> requireLine(line.line()));
                if (receipt(receipt.deliveryIdentifier()).isPresent()) {
                    throw new IllegalArgumentException("§9.19 delivery identifier already used: "
                            + receipt.deliveryIdentifier());
                }
                yield appended(receipt);
            }
            case PaymentEvent payment -> acceptPayment(payment);
            case DiscountEvent discount -> {
                requireStatus("§9.17", "discounted", OrderStatus.OPEN);
                yield appended(discount);
            }
        };
    }

    private Order acceptPayment(PaymentEvent event) {
        switch (event) {
            case AcceptPaymentEvent e -> requireKind("§9.20", "accepts payments", OrderKind.SALES);
            case MakeRefundEvent e -> requireKind("§9.20", "makes refunds", OrderKind.SALES);
            case MakePaymentEvent e -> requireKind("§9.20", "makes payments", OrderKind.PURCHASE);
            case AcceptRefundEvent e -> requireKind("§9.20", "accepts refunds", OrderKind.PURCHASE);
            case InvoiceEvent e -> {}
        }
        if (event instanceof MakeRefundEvent || event instanceof AcceptRefundEvent) {
            requireStatus("§9.20", "refunded", OrderStatus.OPEN, OrderStatus.CANCELLED);
        } else {
            requireStatus("§9.20", "paid or invoiced", OrderStatus.OPEN);
        }
        if (event.line() != null) {
            requireLine(event.line());
        }
        if (event.payment().payment().amount().amount().signum() <= 0) {
            throw new IllegalArgumentException("§9.20 a payment's amount must be positive");
        }
        if ((event instanceof MakeRefundEvent || event instanceof AcceptRefundEvent)
                && event.payment().payment().amount().greaterThan(amountPaid())) {
            throw new RuleViolationException("§9.20", "a refund can't exceed the amount paid, "
                    + amountPaid().amount().toPlainString());
        }
        return appended(event);
    }

    // ---- money (§9.20) ----

    /** The sum of the invoices; zero if there are none. */
    public Money amountInvoiced() {
        Money total = zero();
        for (OrderEvent event : events) {
            if (event instanceof InvoiceEvent invoice) {
                total = total.add(invoice.payment().payment().amount());
            }
        }
        return total;
    }

    /**
     * Payments in less refunds out: accepted payments less refunds made on a sales order, payments made less refunds
     * accepted on a purchase order.
     */
    public Money amountPaid() {
        Money total = zero();
        for (OrderEvent event : events) {
            switch (event) {
                case AcceptPaymentEvent e -> total = total.add(e.payment().payment().amount());
                case MakePaymentEvent e -> total = total.add(e.payment().payment().amount());
                case MakeRefundEvent e -> total = total.subtract(e.payment().payment().amount());
                case AcceptRefundEvent e -> total = total.subtract(e.payment().payment().amount());
                default -> {}
            }
        }
        return total;
    }

    /** The discounted total less the amount paid; negative when overpaid. */
    public Money balance() {
        return discountedTotal().subtract(amountPaid());
    }

    /**
     * Records items rejected from an earlier despatch (sales order) or delivery (purchase order), replacing that
     * event in the trail with an updated copy (§9.18–9.19). Allowed in any status once the event exists.
     *
     * @throws NoSuchElementException if there is no such despatch or delivery, or it has no line {@code lineId}
     * @throws IllegalArgumentException if more items would be rejected than the line brought
     */
    public Order rejectItems(
            String despatchOrDeliveryIdentifier, OrderLineIdentifier lineId, List<RejectedItem> rejectedItems) {
        Objects.requireNonNull(despatchOrDeliveryIdentifier, "despatchOrDeliveryIdentifier");
        Objects.requireNonNull(lineId, "lineId");
        List<RejectedItem> rejected = List.copyOf(Objects.requireNonNull(rejectedItems, "rejectedItems"));
        if (rejected.isEmpty()) {
            throw new IllegalArgumentException("§9.18 rejectItems needs at least one rejected item");
        }
        if (kind == OrderKind.SALES) {
            DespatchEvent despatch = despatch(despatchOrDeliveryIdentifier).orElseThrow(() ->
                    new NoSuchElementException("order " + id.identifier() + " has no despatch "
                            + despatchOrDeliveryIdentifier));
            return replaced(despatch, despatch.withLine(lineId, line -> line.withRejected(rejected)));
        }
        ReceiptEvent receipt = requireReceipt(despatchOrDeliveryIdentifier);
        return replaced(receipt, receipt.withLine(lineId, line -> line.withRejected(rejected)));
    }

    /**
     * Records that the items on one line of an earlier delivery have been checked, replacing that event in the trail
     * with an updated copy (§9.19).
     *
     * @throws NoSuchElementException if there is no such delivery, or it has no line {@code lineId}
     */
    public Order markAssessed(String deliveryIdentifier, OrderLineIdentifier lineId) {
        Objects.requireNonNull(lineId, "lineId");
        ReceiptEvent receipt = requireReceipt(Objects.requireNonNull(deliveryIdentifier, "deliveryIdentifier"));
        return replaced(receipt, receipt.withLine(lineId, ReceiptLine::assessed));
    }

    /**
     * Records items sent back after the order was cancelled, replacing the cancellation in the trail with a copy
     * whose returned items are its own followed by {@code returnedItems} (§9.12, §9.25.4, §9.28.5). Each item names
     * a line of the order. Returns aren't counted against deliveries and change no derived quantity.
     *
     * @param cancellation the cancellation as it sits in {@link #events()}
     * @throws NoSuchElementException if the trail holds no such cancellation, or an item names a line the order lacks
     * @throws IllegalArgumentException if {@code returnedItems} is empty
     */
    public Order returnItems(CancelEvent cancellation, List<ReturnedItem> returnedItems) {
        Objects.requireNonNull(cancellation, "cancellation");
        List<ReturnedItem> returned = requireReturned("§9.12", returnedItems);
        requireInTrail(cancellation, "cancellation");
        returned.forEach(item -> requireLine(item.line()));
        return replaced(cancellation, cancellation.withReturned(returned));
    }

    /**
     * Records surplus items sent back after a line amendment, replacing the amendment in the trail with a copy whose
     * returned items are its own followed by {@code returnedItems} (§9.14, §9.25.4, §9.28.5). Each item names a line
     * of the order or one its trail refers to, so a line replaced, or added and later deleted, still takes returns.
     * Allowed in any status once the amendment exists.
     *
     * @param amendment the amendment as it sits in {@link #events()}, holding its original line
     * @throws NoSuchElementException if the trail holds no such amendment, or an item names a line the order never had
     * @throws IllegalArgumentException if {@code returnedItems} is empty
     */
    public Order returnItems(AmendOrderLineEvent amendment, List<ReturnedItem> returnedItems) {
        Objects.requireNonNull(amendment, "amendment");
        List<ReturnedItem> returned = requireReturned("§9.14", returnedItems);
        requireInTrail(amendment, "amendment");
        Set<OrderLineIdentifier> referenced = referencedLineIdentifiers();
        returned.stream()
                .filter(item -> !referenced.contains(item.line()))
                .forEach(item -> requireLine(item.line()));
        return replaced(amendment, amendment.withReturned(returned));
    }

    private static List<ReturnedItem> requireReturned(String section, List<ReturnedItem> returnedItems) {
        List<ReturnedItem> returned = List.copyOf(Objects.requireNonNull(returnedItems, "returnedItems"));
        if (returned.isEmpty()) {
            throw new IllegalArgumentException(section + " returnItems needs at least one returned item");
        }
        return returned;
    }

    private void requireInTrail(OrderEvent event, String what) {
        if (!events.contains(event)) {
            throw new NoSuchElementException("order " + id.identifier() + " has no such " + what + ": " + event);
        }
    }

    // ---- derived quantities (§9.18–9.19) ----

    /** Items of the line sent out by despatches; always 0 on a purchase order. */
    public int numberDespatched(OrderLineIdentifier lineId) {
        requireLine(lineId);
        return events.stream()
                .flatMap(event -> event instanceof DespatchEvent despatch ? despatch.lines().stream()
                        : Stream.<DespatchLine>empty())
                .filter(line -> line.line().equals(lineId))
                .mapToInt(DespatchLine::numberDespatched)
                .sum();
    }

    /** Items of the line brought by deliveries; always 0 on a sales order. */
    public int numberReceived(OrderLineIdentifier lineId) {
        return receiptLines(lineId).mapToInt(ReceiptLine::numberReceived).sum();
    }

    /** Items of the line received and not rejected; always 0 on a sales order. */
    public int numberAccepted(OrderLineIdentifier lineId) {
        return receiptLines(lineId).mapToInt(ReceiptLine::numberAccepted).sum();
    }

    /**
     * Items of the line still to come: ordered less despatched (sales) or less accepted (purchase), never below 0.
     * Surplus isn't refused (§9.19), so it doesn't make this negative.
     */
    public int numberOutstanding(OrderLineIdentifier lineId) {
        int ordered = requireLine(lineId).numberOrdered();
        int delivered = kind == OrderKind.SALES ? numberDespatched(lineId) : numberAccepted(lineId);
        return Math.max(0, ordered - delivered);
    }

    private Stream<ReceiptLine> receiptLines(OrderLineIdentifier lineId) {
        requireLine(lineId);
        return events.stream()
                .flatMap(event -> event instanceof ReceiptEvent receipt ? receipt.lines().stream()
                        : Stream.<ReceiptLine>empty())
                .filter(line -> line.line().equals(lineId));
    }

    private Optional<DespatchEvent> despatch(String despatchIdentifier) {
        return events.stream()
                .flatMap(event -> event instanceof DespatchEvent despatch
                        && despatch.despatchIdentifier().equals(despatchIdentifier)
                        ? Stream.of(despatch) : Stream.<DespatchEvent>empty())
                .findFirst();
    }

    private Optional<ReceiptEvent> receipt(String deliveryIdentifier) {
        return events.stream()
                .flatMap(event -> event instanceof ReceiptEvent receipt
                        && receipt.deliveryIdentifier().equals(deliveryIdentifier)
                        ? Stream.of(receipt) : Stream.<ReceiptEvent>empty())
                .findFirst();
    }

    private ReceiptEvent requireReceipt(String deliveryIdentifier) {
        return receipt(deliveryIdentifier).orElseThrow(() -> new NoSuchElementException(
                "order " + id.identifier() + " has no delivery " + deliveryIdentifier));
    }

    private Order replaced(OrderEvent original, OrderEvent replacement) {
        List<OrderEvent> changed = new ArrayList<>(events);
        changed.set(changed.indexOf(original), replacement);
        return with(parties, orderReceiver, lines, charges, termsAndConditions, changed);
    }

    private void requireKind(String section, String what, OrderKind allowed) {
        if (kind != allowed) {
            throw new RuleViolationException(section, "only a " + allowed + " order " + what);
        }
    }

    private Order acceptAmendOrderLine(AmendOrderLineEvent amend) {
        requireStatus("§9.13", "amended", OrderStatus.OPEN);
        amend.returnedItems().forEach(item -> requireLine(item.line()));
        if (amend.newOrderLine() != null && !amend.newOrderLine().id().equals(amend.target())
                && referencedLineIdentifiers().contains(amend.newOrderLine().id())) {
            throw new IllegalArgumentException("§9.5 line identifier already used in this order's history: "
                    + amend.newOrderLine().id().identifier());
        }
        List<OrderLine> changed = new ArrayList<>(lines);
        OrderLine original = null;
        if (amend.target() == null) {
            changed.add(amend.newOrderLine());
        } else {
            original = requireLine(amend.target());
            int index = changed.indexOf(original);
            if (amend.newOrderLine() == null) {
                changed.remove(index);
            } else {
                changed.set(index, amend.newOrderLine());
            }
        }
        Order amended = with(parties, orderReceiver, changed, charges, termsAndConditions, events);
        amended.requireComplete();
        return amended.appended(amend.withOriginal(original));
    }

    /** Every line identifier the trail refers to, so a deleted line's identifier is never given to a new line. */
    private Set<OrderLineIdentifier> referencedLineIdentifiers() {
        Set<OrderLineIdentifier> ids = new HashSet<>();
        for (OrderEvent event : events) {
            switch (event) {
                case DespatchEvent e -> e.lines().forEach(l -> ids.add(l.line()));
                case ReceiptEvent e -> e.lines().forEach(l -> ids.add(l.line()));
                case PaymentEvent e -> {
                    if (e.line() != null) {
                        ids.add(e.line());
                    }
                }
                case CancelEvent e -> e.returnedItems().forEach(item -> ids.add(item.line()));
                case AmendOrderLineEvent e -> {
                    if (e.target() != null) {
                        ids.add(e.target());
                    }
                    if (e.newOrderLine() != null) {
                        ids.add(e.newOrderLine().id());
                    }
                    e.returnedItems().forEach(item -> ids.add(item.line()));
                }
                case AmendPartySummaryEvent e -> {
                    if (e.line() != null) {
                        ids.add(e.line());
                    }
                }
                default -> {}
            }
        }
        return ids;
    }

    private Order acceptAmendPartySummary(AmendPartySummaryEvent amend) {
        requireStatus("§9.13", "amended", OrderStatus.OPEN);
        PartySummaryRoleInOrder role = amend.role();
        boolean deleting = amend.newSummary() == null && amend.newReceiver() == null;
        Order amended;
        AmendPartySummaryEvent recorded;
        switch (role) {
            case ORDER_RECEIVER -> {
                requirePresent(orderReceiver, deleting, role);
                amended = with(parties, amend.newReceiver(), lines, charges, termsAndConditions, events);
                recorded = amend.withOriginal(null, orderReceiver);
            }
            case ORDER_LINE_RECEIVER -> {
                OrderLine line = requireLine(amend.line());
                requirePresent(line.receiver(), deleting, role);
                OrderLine changedLine = new OrderLine(line.id(), line.productType(), line.serialNumber(),
                        line.description(), line.comment(), line.numberOrdered(), line.unitPrice(),
                        line.expectedDeliveryDate(), amend.newReceiver(), line.taxes(), line.charges());
                List<OrderLine> changed = new ArrayList<>(lines);
                changed.set(changed.indexOf(line), changedLine);
                amended = with(parties, orderReceiver, changed, charges, termsAndConditions, events);
                recorded = amend.withOriginal(null, line.receiver());
            }
            default -> {
                PartySummary original = parties.get(role);
                requirePresent(original, deleting, role);
                Map<PartySummaryRoleInOrder, PartySummary> changed = new EnumMap<>(PartySummaryRoleInOrder.class);
                changed.putAll(parties);
                if (deleting) {
                    changed.remove(role);
                } else {
                    changed.put(role, amend.newSummary());
                }
                amended = with(changed, orderReceiver, lines, charges, termsAndConditions, events);
                recorded = amend.withOriginal(original, null);
            }
        }
        amended.requireComplete();
        return amended.appended(recorded);
    }

    private void requirePresent(Object current, boolean deleting, PartySummaryRoleInOrder role) {
        if (deleting && current == null) {
            throw new NoSuchElementException("order " + id.identifier() + " has no " + role + " to delete");
        }
    }

    private Order acceptOpen(OpenEvent open) {
        requireStatus("§9.12", "opened", OrderStatus.INITIALIZING);
        requireComplete();
        return appended(open);
    }

    /** Lines, the four mandatory roles and a receiver for every line (§9.12). */
    private void requireComplete() {
        if (lines.isEmpty()) {
            throw new RuleViolationException("§9.12", "an order needs at least one line");
        }
        for (PartySummaryRoleInOrder role : PartySummaryRoleInOrder.values()) {
            if (role.isMandatory() && !parties.containsKey(role)) {
                throw new RuleViolationException("§9.12", "an order needs a " + role);
            }
        }
        if (orderReceiver == null) {
            for (OrderLine line : lines) {
                if (line.receiver() == null) {
                    throw new RuleViolationException("§9.12",
                            "line " + line.id().identifier() + " has no delivery receiver and the order has none");
                }
            }
        }
        requireNoPartyOnBothSides();
    }

    /**
     * A party can't buy from itself: no identifier plays both a buying and a selling role. Goes beyond the book,
     * which only says such an order is hard to imagine (§9.6).
     */
    private void requireNoPartyOnBothSides() {
        Set<PartyIdentifier> identified = new LinkedHashSet<>();
        parties.values().forEach(summary -> identified.add(summary.identifier()));
        if (orderReceiver != null) {
            identified.add(orderReceiver.summary().identifier());
        }
        lines.stream().map(OrderLine::receiver).filter(Objects::nonNull)
                .forEach(receiver -> identified.add(receiver.summary().identifier()));
        identified.remove(null);
        for (PartyIdentifier party : identified) {
            Set<PartySummaryRoleInOrder> roles = rolesOf(party);
            Set<OrderSide> sides = EnumSet.noneOf(OrderSide.class);
            roles.forEach(role -> sides.add(role.side()));
            if (sides.size() > 1) {
                throw new RuleViolationException("§9.6", "party " + party.identifier()
                        + " plays both buying and selling roles " + roles + ": it can't buy from itself");
            }
        }
    }

    // ---- helpers ----

    private void requireInitializing() {
        if (status() != OrderStatus.INITIALIZING) {
            throw new RuleViolationException("§9.13",
                    "a " + status() + " order changes only through amend events");
        }
    }

    private void requireStatus(String section, String what, OrderStatus... allowed) {
        OrderStatus status = status();
        for (OrderStatus candidate : allowed) {
            if (candidate == status) {
                return;
            }
        }
        throw new RuleViolationException(section, "a " + status + " order can't be " + what);
    }

    private OrderLine requireLine(OrderLineIdentifier lineId) {
        return line(lineId).orElseThrow(() -> new NoSuchElementException(
                "order " + id.identifier() + " has no line " + Objects.requireNonNull(lineId, "lineId").identifier()));
    }

    private Order appended(OrderEvent event) {
        List<OrderEvent> changed = new ArrayList<>(events);
        changed.add(event);
        return with(parties, orderReceiver, lines, charges, termsAndConditions, changed);
    }

    private Order with(
            Map<PartySummaryRoleInOrder, PartySummary> parties,
            DeliveryReceiver orderReceiver,
            List<OrderLine> lines,
            List<ChargeLine> charges,
            String termsAndConditions,
            List<OrderEvent> events) {
        return new Order(id, kind, dateCreated, salesChannel, termsAndConditions, parties, orderReceiver, lines,
                charges, dateSent, datePurchaseOrderReceived, customerPurchaseOrderReference, events);
    }

    private Money zero() {
        Currency currency = currency(lines, charges)
                .orElseThrow(() -> new IllegalStateException("an order with no lines or charges has no currency"));
        return new Money(BigDecimal.ZERO, currency);
    }

    private static Optional<Currency> currency(List<OrderLine> lines, List<ChargeLine> charges) {
        if (!lines.isEmpty()) {
            return Optional.of(lines.getFirst().unitPrice().currency());
        }
        if (!charges.isEmpty()) {
            return Optional.of(charges.getFirst().amount().currency());
        }
        return Optional.empty();
    }

    private static void requireUniqueLineIdentifiers(List<OrderLine> lines, List<ChargeLine> charges) {
        Set<OrderLineIdentifier> ids = new HashSet<>();
        List<OrderLineIdentifier> all = new ArrayList<>();
        for (OrderLine line : lines) {
            all.add(line.id());
            line.charges().forEach(charge -> all.add(charge.id()));
        }
        charges.forEach(charge -> all.add(charge.id()));
        for (OrderLineIdentifier lineId : all) {
            if (!ids.add(lineId)) {
                throw new IllegalArgumentException("§9.5 line identifier already used: " + lineId.identifier());
            }
        }
    }

    private static void requireOneCurrency(List<OrderLine> lines, List<ChargeLine> charges, List<OrderEvent> events) {
        Optional<Currency> first = currency(lines, charges);
        if (first.isEmpty()) {
            return;
        }
        Currency currency = first.get();
        List<Money> amounts = new ArrayList<>();
        lines.forEach(line -> amounts.add(line.unitPrice()));
        charges.forEach(charge -> amounts.add(charge.amount()));
        for (OrderEvent event : events) {
            if (event instanceof PaymentEvent payment) {
                amounts.add(payment.payment().payment().amount());
            }
            if (event instanceof DiscountEvent discount) {
                discount.discounts().forEach(d -> {
                    if (d instanceof MonetaryDiscount monetary) {
                        amounts.add(monetary.amount());
                    }
                });
            }
        }
        for (Money amount : amounts) {
            requireCurrency(currency, amount);
        }
    }

    private static void requireCurrency(Currency currency, Money amount) {
        if (!amount.currency().equals(currency)) {
            throw new IllegalArgumentException("§9.3 an order's amounts must be in one currency: "
                    + currency.alphabeticCode() + " and " + amount.currency().alphabeticCode());
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Order that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
