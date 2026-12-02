package dev.archetypes.order;

/** Whether an order buys or sells (§9.4). */
public enum OrderKind {
    /** An order the business sends to a vendor. */
    PURCHASE,
    /** An order the business receives from a customer. */
    SALES
}
