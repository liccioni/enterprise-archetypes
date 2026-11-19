package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * Allows roles of two named types to form a relationship of a given type, one on each side (§5.7).
 *
 * <p>The sides aren't interchangeable: an (Employer, Employee) constraint doesn't allow (Employee, Employer).
 *
 * @param clientRoleTypeName name of the role type allowed on the client side
 * @param supplierRoleTypeName name of the role type allowed on the supplier side
 */
public record PartyRelationshipConstraint(String clientRoleTypeName, String supplierRoleTypeName) {

    public PartyRelationshipConstraint {
        Preconditions.requireNonBlank(clientRoleTypeName, "clientRoleTypeName");
        Preconditions.requireNonBlank(supplierRoleTypeName, "supplierRoleTypeName");
    }

    public boolean canFormRelationship(PartyRoleType client, PartyRoleType supplier) {
        Objects.requireNonNull(client, "client");
        Objects.requireNonNull(supplier, "supplier");
        return clientRoleTypeName.equals(client.name()) && supplierRoleTypeName.equals(supplier.name());
    }
}
