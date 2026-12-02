package dev.archetypes.crm;

import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.util.Objects;
import java.util.Set;

/**
 * The role types the CRM archetype is built from (§6.3, §6.6).
 *
 * <p>The book draws Customer, CustomerAgent and CustomerServiceRepresentative as PartyRole subclasses; here they are
 * {@link PartyRoleType}s held as data, and a role is recognised by its type's name, so a host may register its own
 * "Customer" type with other constraints.
 */
public final class CrmRoleTypes {

    public static final String CUSTOMER_NAME = "Customer";
    public static final String CUSTOMER_AGENT_NAME = "Customer agent";
    public static final String CUSTOMER_SERVICE_REPRESENTATIVE_NAME = "Customer service representative";

    /** A person or organization that buys, or may buy, from the business (§6.3). */
    public static final PartyRoleType CUSTOMER = new PartyRoleType(CUSTOMER_NAME,
            "buys, or may buy, goods or services", personOrOrganization());

    /** A person or organization acting on behalf of a customer (§6.6). */
    public static final PartyRoleType CUSTOMER_AGENT = new PartyRoleType(CUSTOMER_AGENT_NAME,
            "acts on behalf of a customer", personOrOrganization());

    /** A person who deals with customers for the business (§6.6). */
    public static final PartyRoleType CUSTOMER_SERVICE_REPRESENTATIVE = new PartyRoleType(
            CUSTOMER_SERVICE_REPRESENTATIVE_NAME, "deals with customers for the business",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)));

    private CrmRoleTypes() {}

    public static boolean isCustomer(PartyRole role) {
        return hasTypeName(role, CUSTOMER_NAME);
    }

    public static boolean isCustomerAgent(PartyRole role) {
        return hasTypeName(role, CUSTOMER_AGENT_NAME);
    }

    public static boolean isRepresentative(PartyRole role) {
        return hasTypeName(role, CUSTOMER_SERVICE_REPRESENTATIVE_NAME);
    }

    /** Whether the role is on the customer side of a communication: a Customer or a CustomerAgent (§6.6). */
    public static boolean isCustomerSide(PartyRole role) {
        return isCustomer(role) || isCustomerAgent(role);
    }

    private static boolean hasTypeName(PartyRole role, String name) {
        Objects.requireNonNull(role, "role");
        return role.type().name().equals(name);
    }

    private static Set<PartyRoleConstraint> personOrOrganization() {
        return Set.of(new PartyRoleConstraint(PartyKind.PERSON), new PartyRoleConstraint(PartyKind.ORGANIZATION));
    }
}
