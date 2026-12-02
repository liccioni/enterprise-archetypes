package dev.archetypes.order;

import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Who authorized an order event, and when (§9.11).
 *
 * @param signatures the parties who authorized it; empty when no authorization is needed
 * @param dateAuthorized when it was authorized; nullable only when there are no signatures
 */
public record Authorization(List<PartySignature> signatures, Instant dateAuthorized) {

    /** No authorization needed. */
    public static final Authorization NONE = new Authorization(List.of(), null);

    public Authorization {
        signatures = List.copyOf(Objects.requireNonNull(signatures, "signatures"));
        if (!signatures.isEmpty() && dateAuthorized == null) {
            throw new IllegalArgumentException("§9.11 a signed authorization needs dateAuthorized");
        }
    }
}
