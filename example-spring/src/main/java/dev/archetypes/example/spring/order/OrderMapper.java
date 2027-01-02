package dev.archetypes.example.spring.order;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.support.Amounts;
import dev.archetypes.money.Money;
import dev.archetypes.order.ChargeLine;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Maps an {@link Order} to its {@link OrderEntity} and back. Pure functions; no Spring. */
public final class OrderMapper {

    private OrderMapper() {}

    /**
     * A new entity holding every field of {@code order}; its {@code seq} is left for the manager to set. The status
     * isn't stored: it is derived from the trail.
     *
     * @throws java.util.NoSuchElementException if an amount is in a currency {@code currencies} doesn't know
     */
    public static OrderEntity toEntity(Order order, CurrencyRegistry currencies) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(currencies, "currencies");
        OrderEntity entity = new OrderEntity(order.id().identifier(), order.kind(), order.dateCreated());
        entity.salesChannel = order.salesChannel();
        entity.termsAndConditions = order.termsAndConditions();
        order.parties().forEach((role, summary) -> entity.parties.put(role, toEmbeddable(summary)));
        entity.orderReceiver = toEmbeddable(order.orderReceiver());
        order.lines().forEach(line -> entity.lines.add(toEntity(line, currencies)));
        order.charges().forEach(charge -> entity.charges.add(toEmbeddable(charge, currencies)));
        entity.dateSent = order.dateSent();
        entity.datePurchaseOrderReceived = order.datePurchaseOrderReceived();
        entity.customerPurchaseOrderReference = order.customerPurchaseOrderReference();
        entity.events = OrderEventsJson.toJson(order.events(), currencies);
        return entity;
    }

    public static Order toOrder(OrderEntity entity, CurrencyRegistry currencies) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(currencies, "currencies");
        Map<PartySummaryRoleInOrder, PartySummary> parties = new EnumMap<>(PartySummaryRoleInOrder.class);
        entity.parties.forEach((role, summary) -> parties.put(role, toPartySummary(summary)));
        return new Order(new OrderIdentifier(entity.id), entity.kind, entity.dateCreated, entity.salesChannel,
                entity.termsAndConditions, parties, toReceiver(entity.orderReceiver),
                entity.lines.stream().map(line -> toOrderLine(line, currencies)).toList(),
                entity.charges.stream().map(charge -> toChargeLine(charge, currencies)).toList(),
                entity.dateSent, entity.datePurchaseOrderReceived, entity.customerPurchaseOrderReference,
                OrderEventsJson.fromJson(entity.events, currencies));
    }

    private static OrderLineEntity toEntity(OrderLine line, CurrencyRegistry currencies) {
        OrderLineEntity entity = new OrderLineEntity(line.id().identifier(), line.productType().identifier(),
                line.serialNumber() == null ? null : line.serialNumber().identifier(), line.description(),
                line.comment(), line.numberOrdered(), Amounts.toColumn(line.unitPrice().amount()),
                currencies.codeOf(line.unitPrice().currency()), line.expectedDeliveryDate(),
                toEmbeddable(line.receiver()), OrderEventsJson.taxesToJson(line.taxes()));
        line.charges().forEach(charge -> entity.charges.add(toEmbeddable(charge, currencies)));
        return entity;
    }

    private static OrderLine toOrderLine(OrderLineEntity entity, CurrencyRegistry currencies) {
        return new OrderLine(new OrderLineIdentifier(entity.lineIdentifier), new ProductIdentifier(entity.productType),
                entity.serialNumber == null ? null : new SerialNumber(entity.serialNumber), entity.description,
                entity.comment, entity.numberOrdered, money(entity.unitPrice, entity.currencyCode, currencies),
                entity.expectedDeliveryDate, toReceiver(entity.receiver),
                OrderEventsJson.taxesFromJson(entity.taxes),
                entity.charges.stream().map(charge -> toChargeLine(charge, currencies)).toList());
    }

    private static ChargeLineEmbeddable toEmbeddable(ChargeLine charge, CurrencyRegistry currencies) {
        return new ChargeLineEmbeddable(charge.id().identifier(), Amounts.toColumn(charge.amount().amount()),
                currencies.codeOf(charge.amount().currency()), charge.description(), charge.comment(),
                OrderEventsJson.taxesToJson(charge.taxes()));
    }

    private static ChargeLine toChargeLine(ChargeLineEmbeddable charge, CurrencyRegistry currencies) {
        return new ChargeLine(new OrderLineIdentifier(charge.lineIdentifier),
                money(charge.amount, charge.currencyCode, currencies), charge.description, charge.comment,
                OrderEventsJson.taxesFromJson(charge.taxes));
    }

    private static PartySummaryEmbeddable toEmbeddable(PartySummary summary) {
        return new PartySummaryEmbeddable(
                summary.identifier() == null ? null : summary.identifier().identifier(),
                summary.roleIdentifier() == null ? null : summary.roleIdentifier().identifier(), summary.name(),
                summary.address(), summary.telephoneNumber(), summary.emailAddress());
    }

    private static PartySummary toPartySummary(PartySummaryEmbeddable summary) {
        return new PartySummary(
                summary.partyIdentifier == null ? null : new PartyIdentifier(summary.partyIdentifier),
                summary.roleIdentifier == null ? null : new PartyRoleIdentifier(summary.roleIdentifier),
                summary.name, summary.address, summary.telephoneNumber, summary.emailAddress);
    }

    private static DeliveryReceiverEmbeddable toEmbeddable(DeliveryReceiver receiver) {
        if (receiver == null) {
            return null;
        }
        PartySummary summary = receiver.summary();
        return new DeliveryReceiverEmbeddable(
                summary.identifier() == null ? null : summary.identifier().identifier(),
                summary.roleIdentifier() == null ? null : summary.roleIdentifier().identifier(), summary.name(),
                summary.address(), summary.telephoneNumber(), summary.emailAddress(),
                receiver.deliveryInstructions());
    }

    /** The receiver, or {@code null} when there is none: JPA gives a null or all-null embeddable for that. */
    private static DeliveryReceiver toReceiver(DeliveryReceiverEmbeddable receiver) {
        if (receiver == null || receiver.name == null) {
            return null;
        }
        return new DeliveryReceiver(new PartySummary(
                receiver.partyIdentifier == null ? null : new PartyIdentifier(receiver.partyIdentifier),
                receiver.roleIdentifier == null ? null : new PartyRoleIdentifier(receiver.roleIdentifier),
                receiver.name, receiver.address, receiver.telephoneNumber, receiver.emailAddress),
                receiver.deliveryInstructions);
    }

    private static Money money(BigDecimal amount, String currencyCode, CurrencyRegistry currencies) {
        return new Money(Amounts.fromColumn(amount), currencies.currency(currencyCode));
    }
}
