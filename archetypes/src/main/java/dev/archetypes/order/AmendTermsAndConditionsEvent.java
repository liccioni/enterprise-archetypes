package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * Sets, changes or deletes the terms and conditions of an open order (§9.16).
 *
 * <p>The caller leaves {@code oldTermsAndConditions} null: {@link Order#accept(OrderEvent)} records a copy holding
 * the terms replaced.
 *
 * @param authorization who approved the change
 * @param reason nullable
 * @param newTermsAndConditions nullable, deleting the terms
 * @param oldTermsAndConditions the terms replaced; null until accepted, and null if there were none
 */
public record AmendTermsAndConditionsEvent(
        Authorization authorization, String reason, String newTermsAndConditions, String oldTermsAndConditions)
        implements OrderEvent {

    public AmendTermsAndConditionsEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        Preconditions.requireNullOrNonBlank(newTermsAndConditions, "newTermsAndConditions");
        Preconditions.requireNullOrNonBlank(oldTermsAndConditions, "oldTermsAndConditions");
    }

    AmendTermsAndConditionsEvent withOld(String old) {
        return new AmendTermsAndConditionsEvent(authorization, reason, newTermsAndConditions, old);
    }
}
