package dev.archetypes.product;

/**
 * The kinds of fixed relationship between product types (§7.20, Table 7.8). The book's six subclasses of
 * ProductRelationship add no attributes, only meaning, so they are an enum here.
 */
public enum ProductRelationshipKind {
    /** The suppliers are upgrades to the client, for up-selling (§7.21). */
    UPGRADABLE_TO,
    /** An instance of the client may be swapped for an instance of a supplier. */
    SUBSTITUTED_BY,
    /** The client is obsolete and must be replaced by one of the suppliers. */
    REPLACED_BY,
    /** The client may be complemented by a supplier, for cross-selling (§7.21). */
    COMPLEMENTED_BY,
    /** The client is compatible with every supplier. */
    COMPATIBLE_WITH,
    /** The client is compatible with none of the suppliers. */
    INCOMPATIBLE_WITH
}
