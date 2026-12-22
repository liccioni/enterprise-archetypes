package dev.archetypes.order;

/** The roles a party plays in an order (§9.6, Table 9.7). */
public enum PartySummaryRoleInOrder {
    VENDOR,
    SALES_AGENT,
    PAYMENT_RECEIVER,
    ORDER_INITIATOR,
    PURCHASER,
    ORDER_RECEIVER,
    ORDER_LINE_RECEIVER;

    /** Whether the role is on the buying or the selling side (Table 9.7). */
    public OrderSide side() {
        return switch (this) {
            case VENDOR, SALES_AGENT, PAYMENT_RECEIVER -> OrderSide.SELLING;
            case ORDER_INITIATOR, PURCHASER, ORDER_RECEIVER, ORDER_LINE_RECEIVER -> OrderSide.BUYING;
        };
    }

    /** Whether the role is played by a {@link DeliveryReceiver} rather than a plain party summary (§9.7). */
    public boolean isReceiver() {
        return this == ORDER_RECEIVER || this == ORDER_LINE_RECEIVER;
    }

    /** Whether an order can't be opened without the role (§9.6, multiplicity 1). */
    public boolean isMandatory() {
        return this == VENDOR || this == PAYMENT_RECEIVER || this == ORDER_INITIATOR || this == PURCHASER;
    }
}
