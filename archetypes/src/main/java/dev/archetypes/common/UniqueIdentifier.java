package dev.archetypes.common;

/**
 * An identifier that is unique within some context (§4.6).
 *
 * <p>Not sealed: later archetypes (products, orders) add their own identifiers.
 */
public interface UniqueIdentifier {

    String identifier();
}
