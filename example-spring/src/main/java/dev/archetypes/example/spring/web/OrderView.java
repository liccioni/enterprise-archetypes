package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.MoneyView;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.Money;
import dev.archetypes.order.Discount;
import dev.archetypes.order.MonetaryDiscount;
import dev.archetypes.order.Order;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.OrderLine;
import dev.archetypes.partyrelationship.PartySummary;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * An order in a response (§9.3): its parties by role, its lines and what it comes to.
 *
 * <p>Deliberately not the whole {@link Order}: its events hold the payments, and a payment may carry a card number,
 * so neither events nor payments appear here, only the {@linkplain Order#amountPaid() amount paid}. Parties are
 * shown by identifier and name, without the addresses their summaries hold. Amounts are the library's, unrounded;
 * they are {@code null} while the order has no lines or charges, and so no currency.
 */
public record OrderView(
        String id,
        String kind,
        String status,
        Instant dateCreated,
        String salesChannel,
        Map<String, PartyRef> parties,
        List<LineView> lines,
        MoneyView total,
        MoneyView amountPaid,
        MoneyView balance,
        List<OrderStockView> stock,
        List<DiscountView> discounts,
        MoneyView discountedTotal,
        MoneyView amountInvoiced,
        String termsAndConditions,
        PartyRef orderReceiver,
        List<OrderHistory.HistoryEntry> history,
        ConvertedTotals converted) {

    static OrderView of(Order order) {
        return of(order, List.of());
    }

    static OrderView of(Order order, List<OrderStock.ProductStock> stock) {
        return of(order, stock, null);
    }

    /** Whether the order has anything priced yet, and so has totals. */
    static boolean priced(Order order) {
        return !order.lines().isEmpty() || !order.charges().isEmpty();
    }

    static OrderView of(Order order, List<OrderStock.ProductStock> stock, ConvertedTotals converted) {
        Map<String, PartyRef> parties = new LinkedHashMap<>();
        order.parties().forEach((role, summary) -> parties.put(role.name(), PartyRef.of(summary)));
        boolean priced = priced(order);
        return new OrderView(order.id().identifier(), order.kind().name(), order.status().name(),
                order.dateCreated(), order.salesChannel(), parties,
                order.lines().stream().map(line -> LineView.of(order, line)).toList(),
                priced ? MoneyView.of(order.total()) : null,
                priced ? MoneyView.of(order.amountPaid()) : null,
                priced ? MoneyView.of(order.balance()) : null,
                stock.stream().map(OrderStockView::of).toList(),
                order.discounts().stream().map(DiscountView::of).toList(),
                priced ? MoneyView.of(order.discountedTotal()) : null,
                priced ? MoneyView.of(order.amountInvoiced()) : null,
                order.termsAndConditions(),
                order.orderReceiver() == null ? null : PartyRef.of(order.orderReceiver().summary()),
                OrderHistory.of(order),
                converted);
    }

    /**
     * The order's totals in another currency (Phase 18a), at the untyped rate valid when the order was created; with
     * no such rate, or nothing priced yet, the rate and amounts are null rather than worked out from another rate.
     */
    public record ConvertedTotals(
            String currency, String rate, Instant rateValidFrom, MoneyView total, MoneyView discountedTotal,
            MoneyView amountInvoiced, MoneyView amountPaid, MoneyView balance) {

        static ConvertedTotals of(Order order, Currency target, CurrencyConverter converter) {
            boolean priced = priced(order);
            Optional<ExchangeRate> found = priced
                    ? converter.exchangeRateAt(order.total().currency(), target, order.dateCreated())
                    : Optional.empty();
            if (found.isEmpty()) {
                return new ConvertedTotals(target.alphabeticCode(), null, null, null, null, null, null, null);
            }
            ExchangeRate rate = found.get();
            Function<Money, MoneyView> in = money -> MoneyView.of(converter.exchange(money, target, rate));
            return new ConvertedTotals(target.alphabeticCode(), rate.rate().toPlainString(),
                    rate.validity().validFrom(), in.apply(order.total()), in.apply(order.discountedTotal()),
                    in.apply(order.amountInvoiced()), in.apply(order.amountPaid()), in.apply(order.balance()));
        }
    }

    /** A discount in force (§9.17): a percentage off, or an amount off, and why. */
    public record DiscountView(String kind, String percentage, MoneyView amount, String reason) {

        static DiscountView of(Discount discount) {
            if (discount instanceof PercentageDiscount percent) {
                return new DiscountView("PERCENTAGE", percent.percentage().stripTrailingZeros().toPlainString(), null,
                        percent.reason());
            }
            MonetaryDiscount off = (MonetaryDiscount) discount;
            return new DiscountView("MONETARY", null, MoneyView.of(off.amount()), off.reason());
        }
    }

    /** A party playing a role in the order: its identifier, if the summary has one, and its name. */
    public record PartyRef(String id, String name) {

        static PartyRef of(PartySummary summary) {
            return new PartyRef(summary.identifier() == null ? null : summary.identifier().identifier(),
                    summary.name());
        }
    }

    /** An order line (§9.5), how many of it are still to come, and its taxes, which an amendment carries over. */
    public record LineView(
            String id, String productType, String description, int numberOrdered, int numberOutstanding,
            MoneyView unitPrice, List<TaxView> taxes, PartyRef receiver) {

        static LineView of(Order order, OrderLine line) {
            return new LineView(line.id().identifier(), line.productType().identifier(), line.description(),
                    line.numberOrdered(), order.numberOutstanding(line.id()), MoneyView.of(line.unitPrice()),
                    line.taxes().stream().map(tax -> new TaxView(tax.taxationType(),
                            tax.taxationRate().stripTrailingZeros().toPlainString())).toList(),
                    line.receiver() == null ? null : PartyRef.of(line.receiver().summary()));
        }
    }

    /** A tax on a line: its type and rate in percent, as {@code NewOrder} takes it. */
    public record TaxView(String type, String rate) {}
}
