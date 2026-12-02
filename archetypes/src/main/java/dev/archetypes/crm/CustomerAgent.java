package dev.archetypes.crm;

import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.util.Objects;

/**
 * A party acting on behalf of a customer, such as a solicitor or a relative (§6.6).
 *
 * <p>Wraps a role whose type is named "Customer agent", as {@link Customer} does.
 *
 * @param role a role whose type is named {@value CrmRoleTypes#CUSTOMER_AGENT_NAME}
 * @param represents the role the agent acts for; not the agent's own role
 */
public record CustomerAgent(PartyRole role, PartyRoleIdentifier represents) {

    public CustomerAgent {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(represents, "represents");
        if (!CrmRoleTypes.isCustomerAgent(role)) {
            throw new IllegalArgumentException("role must be a Customer agent role, not " + role.type().name());
        }
        if (represents.equals(role.id())) {
            throw new IllegalArgumentException("a customer agent can't represent itself");
        }
    }
}
