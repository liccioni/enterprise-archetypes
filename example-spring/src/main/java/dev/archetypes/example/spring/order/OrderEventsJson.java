package dev.archetypes.example.spring.order;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.example.spring.persistence.LibraryJson;
import dev.archetypes.money.CardAccount;
import dev.archetypes.money.Cash;
import dev.archetypes.money.Check;
import dev.archetypes.money.CreditAccount;
import dev.archetypes.money.DebitAccount;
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
import dev.archetypes.order.ChargeLine;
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
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.PaymentEvent;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.ReturnedItem;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * An order's event trail as one JSON array and back, written by hand (Decision 3). Each event is an object with a
 * {@code "type"} naming its record; sealed families inside events (payment methods, card accounts) carry a
 * {@code "type"} too. A new event type in the library fails the exhaustive switches here at compile time, rather
 * than being dropped silently.
 *
 * <p>Also holds the JSON for an order line's taxes, which {@link OrderMapper} stores the same way.
 */
public final class OrderEventsJson {

    private OrderEventsJson() {}

    public static String toJson(List<OrderEvent> events, CurrencyRegistry currencies) {
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(currencies, "currencies");
        return Json.write(Json.array(events, event -> event(event, currencies)));
    }

    public static List<OrderEvent> fromJson(String json, CurrencyRegistry currencies) {
        Objects.requireNonNull(currencies, "currencies");
        return List.copyOf(Json.list(Json.read(json), node -> event(node, currencies)));
    }

    static String taxesToJson(List<TaxOnLine> taxes) {
        return Json.write(Json.array(taxes, OrderEventsJson::tax));
    }

    static List<TaxOnLine> taxesFromJson(String json) {
        return Json.list(Json.read(json), OrderEventsJson::tax);
    }

    // ---- events ----

    private static ObjectNode event(OrderEvent event, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        node.put("type", event.getClass().getSimpleName());
        node.set("authorization", authorization(event.authorization()));
        switch (event) {
            case OpenEvent e -> {}
            case CloseEvent e -> {}
            case CancelEvent e -> {
                node.put("reason", e.reason());
                node.set("returnedItems", Json.array(e.returnedItems(), OrderEventsJson::returnedItem));
            }
            case AmendOrderLineEvent e -> {
                node.put("reason", e.reason());
                node.put("target", lineId(e.target()));
                node.set("newOrderLine", orderLine(e.newOrderLine(), currencies));
                node.set("originalOrderLine", orderLine(e.originalOrderLine(), currencies));
                node.set("returnedItems", Json.array(e.returnedItems(), OrderEventsJson::returnedItem));
            }
            case AmendPartySummaryEvent e -> {
                node.put("reason", e.reason());
                node.put("role", e.role().name());
                node.put("line", lineId(e.line()));
                node.set("newSummary", partySummary(e.newSummary()));
                node.set("newReceiver", receiver(e.newReceiver()));
                node.set("originalSummary", partySummary(e.originalSummary()));
                node.set("originalReceiver", receiver(e.originalReceiver()));
            }
            case AmendTermsAndConditionsEvent e -> {
                node.put("reason", e.reason());
                node.put("newTermsAndConditions", e.newTermsAndConditions());
                node.put("oldTermsAndConditions", e.oldTermsAndConditions());
            }
            case DespatchEvent e -> {
                node.put("despatchIdentifier", e.despatchIdentifier());
                Json.putInstant(node, "date", e.date());
                node.put("shippingInstructions", e.shippingInstructions());
                node.set("lines", Json.array(e.lines(), OrderEventsJson::despatchLine));
            }
            case ReceiptEvent e -> {
                node.put("deliveryIdentifier", e.deliveryIdentifier());
                Json.putInstant(node, "date", e.date());
                node.set("lines", Json.array(e.lines(), OrderEventsJson::receiptLine));
            }
            case PaymentEvent e -> {
                node.put("line", lineId(e.line()));
                node.put("invoiceIdentifier", e.invoiceIdentifier());
                node.set("payment", payment(e.payment().payment(), currencies));
                node.put("toAccount", e.payment().toAccount());
                node.put("fromAccount", e.payment().fromAccount());
                if (e instanceof InvoiceEvent invoice) {
                    node.put("despatchIdentifier", invoice.despatchIdentifier());
                }
            }
            case DiscountEvent e -> {
                node.set("discounts", Json.array(e.discounts(), d -> discount(d, currencies)));
                node.put("add", e.add());
            }
        }
        return node;
    }

    private static OrderEvent event(JsonNode node, CurrencyRegistry currencies) {
        String type = Json.requiredString(node, "type");
        Authorization authorization = authorization(node.required("authorization"));
        return switch (type) {
            case "OpenEvent" -> new OpenEvent(authorization);
            case "CloseEvent" -> new CloseEvent(authorization);
            case "CancelEvent" -> new CancelEvent(authorization, Json.string(node, "reason"),
                    Json.list(node.get("returnedItems"), OrderEventsJson::returnedItem));
            case "AmendOrderLineEvent" -> new AmendOrderLineEvent(authorization, Json.string(node, "reason"),
                    lineId(node, "target"), orderLine(node.get("newOrderLine"), currencies),
                    orderLine(node.get("originalOrderLine"), currencies),
                    Json.list(node.get("returnedItems"), OrderEventsJson::returnedItem));
            case "AmendPartySummaryEvent" -> new AmendPartySummaryEvent(authorization, Json.string(node, "reason"),
                    PartySummaryRoleInOrder.valueOf(Json.requiredString(node, "role")), lineId(node, "line"),
                    partySummary(node.get("newSummary")), receiver(node.get("newReceiver")),
                    partySummary(node.get("originalSummary")), receiver(node.get("originalReceiver")));
            case "AmendTermsAndConditionsEvent" -> new AmendTermsAndConditionsEvent(authorization,
                    Json.string(node, "reason"), Json.string(node, "newTermsAndConditions"),
                    Json.string(node, "oldTermsAndConditions"));
            case "DespatchEvent" -> new DespatchEvent(authorization, Json.requiredString(node, "despatchIdentifier"),
                    Json.instant(node, "date"), Json.string(node, "shippingInstructions"),
                    Json.list(node.get("lines"), OrderEventsJson::despatchLine));
            case "ReceiptEvent" -> new ReceiptEvent(authorization, Json.requiredString(node, "deliveryIdentifier"),
                    Json.instant(node, "date"), Json.list(node.get("lines"), OrderEventsJson::receiptLine));
            case "InvoiceEvent" -> new InvoiceEvent(authorization, lineId(node, "line"),
                    Json.string(node, "invoiceIdentifier"), orderPayment(node, currencies),
                    Json.string(node, "despatchIdentifier"));
            case "MakePaymentEvent" -> new MakePaymentEvent(authorization, lineId(node, "line"),
                    Json.string(node, "invoiceIdentifier"), orderPayment(node, currencies));
            case "AcceptRefundEvent" -> new AcceptRefundEvent(authorization, lineId(node, "line"),
                    Json.string(node, "invoiceIdentifier"), orderPayment(node, currencies));
            case "AcceptPaymentEvent" -> new AcceptPaymentEvent(authorization, lineId(node, "line"),
                    Json.string(node, "invoiceIdentifier"), orderPayment(node, currencies));
            case "MakeRefundEvent" -> new MakeRefundEvent(authorization, lineId(node, "line"),
                    Json.string(node, "invoiceIdentifier"), orderPayment(node, currencies));
            case "DiscountEvent" -> new DiscountEvent(authorization,
                    Json.list(node.get("discounts"), d -> discount(d, currencies)), Json.bool(node, "add"));
            default -> throw new IllegalArgumentException("unknown order event type " + type);
        };
    }

    // ---- parts of events ----

    private static ObjectNode authorization(Authorization authorization) {
        ObjectNode node = Json.object();
        node.set("signatures", Json.array(authorization.signatures(), LibraryJson::signature));
        Json.putInstant(node, "dateAuthorized", authorization.dateAuthorized());
        return node;
    }

    private static Authorization authorization(JsonNode node) {
        return new Authorization(Json.list(node.get("signatures"), LibraryJson::signature),
                Json.instant(node, "dateAuthorized"));
    }

    private static ObjectNode returnedItem(ReturnedItem item) {
        ObjectNode node = Json.object();
        node.put("line", item.line().identifier());
        node.put("reason", item.reason());
        return node;
    }

    private static ReturnedItem returnedItem(JsonNode node) {
        return new ReturnedItem(lineId(node, "line"), Json.string(node, "reason"));
    }

    private static ObjectNode rejectedItem(RejectedItem item) {
        ObjectNode node = Json.object();
        node.put("reason", item.reason());
        return node;
    }

    private static RejectedItem rejectedItem(JsonNode node) {
        return new RejectedItem(Json.string(node, "reason"));
    }

    private static ObjectNode despatchLine(DespatchLine line) {
        ObjectNode node = Json.object();
        node.put("line", line.line().identifier());
        node.put("numberDespatched", line.numberDespatched());
        node.set("rejectedItems", Json.array(line.rejectedItems(), OrderEventsJson::rejectedItem));
        return node;
    }

    private static DespatchLine despatchLine(JsonNode node) {
        return new DespatchLine(lineId(node, "line"), Json.integer(node, "numberDespatched"),
                Json.list(node.get("rejectedItems"), OrderEventsJson::rejectedItem));
    }

    private static ObjectNode receiptLine(ReceiptLine line) {
        ObjectNode node = Json.object();
        node.put("line", line.line().identifier());
        node.put("numberReceived", line.numberReceived());
        node.put("isAssessed", line.isAssessed());
        node.set("rejectedItems", Json.array(line.rejectedItems(), OrderEventsJson::rejectedItem));
        return node;
    }

    private static ReceiptLine receiptLine(JsonNode node) {
        return new ReceiptLine(lineId(node, "line"), Json.integer(node, "numberReceived"),
                Json.bool(node, "isAssessed"), Json.list(node.get("rejectedItems"), OrderEventsJson::rejectedItem));
    }

    /** An order line as an amendment records it, or JSON null. */
    private static JsonNode orderLine(OrderLine line, CurrencyRegistry currencies) {
        if (line == null) {
            return null;
        }
        ObjectNode node = Json.object();
        node.put("id", line.id().identifier());
        node.put("productType", line.productType().identifier());
        node.put("serialNumber", line.serialNumber() == null ? null : line.serialNumber().identifier());
        node.put("description", line.description());
        node.put("comment", line.comment());
        node.put("numberOrdered", line.numberOrdered());
        node.set("unitPrice", LibraryJson.money(line.unitPrice(), currencies));
        Json.putInstant(node, "expectedDeliveryDate", line.expectedDeliveryDate());
        node.set("receiver", receiver(line.receiver()));
        node.set("taxes", Json.array(line.taxes(), OrderEventsJson::tax));
        node.set("charges", Json.array(line.charges(), charge -> charge(charge, currencies)));
        return node;
    }

    private static OrderLine orderLine(JsonNode node, CurrencyRegistry currencies) {
        if (isNull(node)) {
            return null;
        }
        String serialNumber = Json.string(node, "serialNumber");
        return new OrderLine(lineId(node, "id"), new ProductIdentifier(Json.requiredString(node, "productType")),
                serialNumber == null ? null : new SerialNumber(serialNumber), Json.string(node, "description"),
                Json.string(node, "comment"), Json.integer(node, "numberOrdered"),
                LibraryJson.money(node.required("unitPrice"), currencies),
                Json.instant(node, "expectedDeliveryDate"), receiver(node.get("receiver")),
                Json.list(node.get("taxes"), OrderEventsJson::tax),
                Json.list(node.get("charges"), charge -> charge(charge, currencies)));
    }

    private static ObjectNode discount(Discount discount, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        node.put("type", discount.getClass().getSimpleName());
        node.put("reason", discount.reason());
        switch (discount) {
            case MonetaryDiscount d -> node.set("amount", LibraryJson.money(d.amount(), currencies));
            case PercentageDiscount d -> Json.putDecimal(node, "percentage", d.percentage());
        }
        return node;
    }

    private static Discount discount(JsonNode node, CurrencyRegistry currencies) {
        String type = Json.requiredString(node, "type");
        String reason = Json.requiredString(node, "reason");
        return switch (type) {
            case "MonetaryDiscount" -> new MonetaryDiscount(LibraryJson.money(node.required("amount"), currencies),
                    reason);
            case "PercentageDiscount" -> new PercentageDiscount(Json.decimal(node, "percentage"), reason);
            default -> throw new IllegalArgumentException("unknown discount type " + type);
        };
    }

    private static ObjectNode charge(ChargeLine charge, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        node.put("id", charge.id().identifier());
        node.set("amount", LibraryJson.money(charge.amount(), currencies));
        node.put("description", charge.description());
        node.put("comment", charge.comment());
        node.set("taxes", Json.array(charge.taxes(), OrderEventsJson::tax));
        return node;
    }

    private static ChargeLine charge(JsonNode node, CurrencyRegistry currencies) {
        return new ChargeLine(lineId(node, "id"), LibraryJson.money(node.required("amount"), currencies),
                Json.string(node, "description"), Json.string(node, "comment"),
                Json.list(node.get("taxes"), OrderEventsJson::tax));
    }

    private static ObjectNode tax(TaxOnLine tax) {
        ObjectNode node = Json.object();
        node.put("taxationType", tax.taxationType());
        Json.putDecimal(node, "taxationRate", tax.taxationRate());
        node.put("comment", tax.comment());
        return node;
    }

    private static TaxOnLine tax(JsonNode node) {
        return new TaxOnLine(Json.string(node, "taxationType"), Json.decimal(node, "taxationRate"),
                Json.string(node, "comment"));
    }

    private static JsonNode partySummary(PartySummary summary) {
        if (summary == null) {
            return null;
        }
        ObjectNode node = Json.object();
        node.put("identifier", summary.identifier() == null ? null : summary.identifier().identifier());
        node.put("roleIdentifier", summary.roleIdentifier() == null ? null : summary.roleIdentifier().identifier());
        node.put("name", summary.name());
        node.put("address", summary.address());
        node.put("telephoneNumber", summary.telephoneNumber());
        node.put("emailAddress", summary.emailAddress());
        return node;
    }

    private static PartySummary partySummary(JsonNode node) {
        if (isNull(node)) {
            return null;
        }
        String identifier = Json.string(node, "identifier");
        String roleIdentifier = Json.string(node, "roleIdentifier");
        return new PartySummary(identifier == null ? null : new PartyIdentifier(identifier),
                roleIdentifier == null ? null : new PartyRoleIdentifier(roleIdentifier), Json.string(node, "name"),
                Json.string(node, "address"), Json.string(node, "telephoneNumber"),
                Json.string(node, "emailAddress"));
    }

    private static JsonNode receiver(DeliveryReceiver receiver) {
        if (receiver == null) {
            return null;
        }
        ObjectNode node = Json.object();
        node.set("summary", partySummary(receiver.summary()));
        node.put("deliveryInstructions", receiver.deliveryInstructions());
        return node;
    }

    private static DeliveryReceiver receiver(JsonNode node) {
        if (isNull(node)) {
            return null;
        }
        return new DeliveryReceiver(partySummary(node.get("summary")), Json.string(node, "deliveryInstructions"));
    }

    // ---- payments ----

    private static OrderPayment orderPayment(JsonNode event, CurrencyRegistry currencies) {
        return new OrderPayment(payment(event.required("payment"), currencies), Json.string(event, "toAccount"),
                Json.string(event, "fromAccount"));
    }

    private static ObjectNode payment(Payment payment, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        node.set("amount", LibraryJson.money(payment.amount(), currencies));
        Json.putInstant(node, "dateMade", payment.dateMade());
        Json.putInstant(node, "dateReceived", payment.dateReceived());
        Json.putInstant(node, "dateDue", payment.dateDue());
        Json.putInstant(node, "dateCleared", payment.dateCleared());
        node.set("method", method(payment.method(), currencies));
        return node;
    }

    private static Payment payment(JsonNode node, CurrencyRegistry currencies) {
        return new Payment(LibraryJson.money(node.required("amount"), currencies), Json.instant(node, "dateMade"),
                Json.instant(node, "dateReceived"), Json.instant(node, "dateDue"), Json.instant(node, "dateCleared"),
                method(node.get("method"), currencies));
    }

    private static JsonNode method(PaymentMethod method, CurrencyRegistry currencies) {
        if (method == null) {
            return null;
        }
        ObjectNode node = Json.object();
        switch (method) {
            case Cash cash -> node.put("type", "Cash");
            case Check check -> {
                node.put("type", "Check");
                node.put("accountName", check.accountName());
                node.put("accountNumber", check.accountNumber());
                node.put("checkNumber", check.checkNumber());
                node.put("payee", check.payee());
                Json.putInstant(node, "dateWritten", check.dateWritten());
                node.put("bankName", check.bankName());
                node.put("bankAddress", check.bankAddress());
                node.put("bankIdentificationNumber", check.bankIdentificationNumber());
            }
            case PaymentCard card -> {
                node.put("type", "PaymentCard");
                node.put("cardAssociationName", card.cardAssociationName());
                node.put("cardNumber", card.cardNumber());
                node.put("nameOnCard", card.nameOnCard());
                Json.putInstant(node, "expiryDate", card.expiryDate());
                node.put("billingAddress", card.billingAddress());
                Json.putInstant(node, "validFrom", card.validFrom());
                node.put("issueNumber", card.issueNumber());
                node.set("account", account(card.account(), currencies));
            }
        }
        return node;
    }

    private static PaymentMethod method(JsonNode node, CurrencyRegistry currencies) {
        if (isNull(node)) {
            return null;
        }
        String type = Json.requiredString(node, "type");
        return switch (type) {
            case "Cash" -> new Cash();
            case "Check" -> new Check(Json.string(node, "accountName"), Json.string(node, "accountNumber"),
                    Json.string(node, "checkNumber"), Json.string(node, "payee"), Json.instant(node, "dateWritten"),
                    Json.string(node, "bankName"), Json.string(node, "bankAddress"),
                    Json.string(node, "bankIdentificationNumber"));
            case "PaymentCard" -> new PaymentCard(Json.string(node, "cardAssociationName"),
                    Json.string(node, "cardNumber"), Json.string(node, "nameOnCard"),
                    Json.instant(node, "expiryDate"), Json.string(node, "billingAddress"),
                    Json.instant(node, "validFrom"), Json.string(node, "issueNumber"),
                    account(node.get("account"), currencies));
            default -> throw new IllegalArgumentException("unknown payment method type " + type);
        };
    }

    private static JsonNode account(CardAccount account, CurrencyRegistry currencies) {
        if (account == null) {
            return null;
        }
        ObjectNode node = Json.object();
        switch (account) {
            case CreditAccount credit -> {
                node.put("type", "CreditAccount");
                node.set("creditLimit", LibraryJson.money(credit.creditLimit(), currencies));
                node.set("dailyWithdrawalLimit", LibraryJson.money(credit.dailyWithdrawalLimit(), currencies));
            }
            case DebitAccount debit -> {
                node.put("type", "DebitAccount");
                node.set("dailyWithdrawalLimit", LibraryJson.money(debit.dailyWithdrawalLimit(), currencies));
            }
        }
        return node;
    }

    private static CardAccount account(JsonNode node, CurrencyRegistry currencies) {
        if (isNull(node)) {
            return null;
        }
        String type = Json.requiredString(node, "type");
        return switch (type) {
            case "CreditAccount" -> new CreditAccount(LibraryJson.money(node.required("creditLimit"), currencies),
                    LibraryJson.money(node.required("dailyWithdrawalLimit"), currencies));
            case "DebitAccount" -> new DebitAccount(
                    LibraryJson.money(node.required("dailyWithdrawalLimit"), currencies));
            default -> throw new IllegalArgumentException("unknown card account type " + type);
        };
    }

    // ---- small helpers ----

    private static String lineId(OrderLineIdentifier id) {
        return id == null ? null : id.identifier();
    }

    private static OrderLineIdentifier lineId(JsonNode node, String field) {
        String id = Json.string(node, field);
        return id == null ? null : new OrderLineIdentifier(id);
    }

    private static boolean isNull(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode();
    }
}
