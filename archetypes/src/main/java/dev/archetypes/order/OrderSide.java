package dev.archetypes.order;

/** Which side of the sale a role in an order is on (§9.6, Table 9.7). */
public enum OrderSide {
    /** Roles that raise, pay for or receive the order. */
    BUYING,
    /** Roles that supply the goods, take the order or receive payment for it. */
    SELLING
}
