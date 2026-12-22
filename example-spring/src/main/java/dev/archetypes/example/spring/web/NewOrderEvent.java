package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderPayment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * An event for an order's audit trail (§9.10): the lifecycle the demo walks through, unsigned. {@code DESPATCH} takes
 * a despatch identifier and lines; {@code ACCEPT_PAYMENT} an amount and currency; {@code CANCEL} a reason.
 */
record NewOrderEvent(
        String type, String despatchIdentifier, List<NewDespatchLine> lines, BigDecimal amount, String currency,
        String reason) {

    static final String TYPES = "OPEN, DESPATCH, ACCEPT_PAYMENT, CLOSE or CANCEL";

    record NewDespatchLine(String line, int quantity) {}

    OrderEvent toEvent(CurrencyRegistry currencies, Instant now) {
        Authorization none = Authorization.NONE;
        return switch (String.valueOf(type)) {
            case "OPEN" -> new OpenEvent(none);
            case "DESPATCH" -> new DespatchEvent(none, despatchIdentifier, now, null,
                    (lines == null ? List.<NewDespatchLine>of() : lines).stream()
                            .map(l -> new DespatchLine(new OrderLineIdentifier(Requests.required(l.line(), "line")),
                                    l.quantity(), List.of()))
                            .toList());
            case "ACCEPT_PAYMENT" -> new AcceptPaymentEvent(none, null, null, new OrderPayment(new Payment(
                    new Money(Requests.required(amount, "amount"), Requests.currency(currencies, currency)))));
            case "CLOSE" -> new CloseEvent(none);
            case "CANCEL" -> new CancelEvent(none, reason, List.of());
            default -> throw new IllegalArgumentException("type must be one of " + TYPES + ": " + type);
        };
    }
}
