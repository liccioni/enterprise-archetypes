package dev.archetypes.crm;

import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.quantity.Quantity;
import java.util.Objects;

/**
 * A party in the role of customer, with the value the business puts on it (§6.3).
 *
 * <p>The book makes Customer a PartyRole subclass; here it wraps a role whose type is named "Customer", so the role
 * itself stays in the {@link dev.archetypes.partyrelationship.PartyRelationshipManager}.
 *
 * @param role a role whose type is named {@value CrmRoleTypes#CUSTOMER_NAME}
 * @param customerValue the customer's value to the business, in whatever metric it uses; nullable
 */
public record Customer(PartyRole role, Quantity customerValue) {

    public Customer {
        Objects.requireNonNull(role, "role");
        if (!CrmRoleTypes.isCustomer(role)) {
            throw new IllegalArgumentException("role must be a Customer role, not " + role.type().name());
        }
    }
}
