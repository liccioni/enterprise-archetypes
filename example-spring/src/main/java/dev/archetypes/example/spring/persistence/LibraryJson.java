package dev.archetypes.example.spring.persistence;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.example.spring.party.AppAuthentication;
import dev.archetypes.example.spring.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.spring.party.AppAuthentication.PasswordCheck;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** JSON for the small library values more than one archetype's JSON holds: signatures, money and party summaries. */
public final class LibraryJson {

    private LibraryJson() {}

    /**
     * A signature as JSON, with its authentication if it has one.
     *
     * @throws IllegalArgumentException if its authentication isn't an {@link AppAuthentication}: a
     *     {@link dev.archetypes.party.PartyAuthentication} of any other type is not this app's, and the app can't
     *     know what to keep of it
     */
    public static ObjectNode signature(PartySignature signature) {
        ObjectNode node = Json.object();
        node.put("partyIdentifier", signature.partyIdentifier().identifier());
        Json.putInstant(node, "when", signature.when());
        node.put("reason", signature.reason());
        switch (signature.authentication()) {
            case null -> { }
            case AppAuthentication authentication -> node.set("authentication", authentication(authentication));
            default -> throw new IllegalArgumentException("can't store a signature's authentication, "
                    + signature.authentication().getClass().getName() + ": this app stores only its own "
                    + AppAuthentication.class.getSimpleName());
        }
        return node;
    }

    public static PartySignature signature(JsonNode node) {
        JsonNode authentication = node.get("authentication");
        return new PartySignature(new PartyIdentifier(Json.requiredString(node, "partyIdentifier")),
                Json.instant(node, "when"), Json.string(node, "reason"),
                authentication == null || authentication.isNull() ? null : authentication(authentication));
    }

    private static ObjectNode authentication(AppAuthentication authentication) {
        ObjectNode node = Json.object();
        node.put("type", authentication.getClass().getSimpleName());
        switch (authentication) {
            case PasswordCheck password -> node.put("userId", password.userId());
            case CertificateCheck certificate -> {
                node.put("issuer", certificate.issuer());
                node.put("serialNumber", certificate.serialNumber());
            }
        }
        return node;
    }

    private static AppAuthentication authentication(JsonNode node) {
        String type = Json.requiredString(node, "type");
        return switch (type) {
            case "PasswordCheck" -> new PasswordCheck(Json.requiredString(node, "userId"));
            case "CertificateCheck" -> new CertificateCheck(Json.requiredString(node, "issuer"),
                    Json.requiredString(node, "serialNumber"));
            default -> throw new IllegalArgumentException("unknown authentication type " + type);
        };
    }

    public static ObjectNode money(Money money, CurrencyRegistry currencies) {
        ObjectNode node = Json.object();
        Json.putDecimal(node, "amount", money.amount());
        node.put("currency", currencies.codeOf(money.currency()));
        return node;
    }

    public static Money money(JsonNode node, CurrencyRegistry currencies) {
        return new Money(Json.decimal(node, "amount"), currencies.currency(Json.requiredString(node, "currency")));
    }

    /** A party summary as JSON; {@code null} for none. */
    public static ObjectNode partySummary(PartySummary summary) {
        if (summary == null) {
            return null;
        }
        ObjectNode node = Json.object();
        node.put("identifier", summary.identifier() == null ? null : summary.identifier().identifier());
        node.put("roleIdentifier", summary.roleIdentifier() == null ? null : summary.roleIdentifier().identifier());
        node.put("name", summary.name());
        node.put("address", summary.address());
        node.put("telephoneNumber", summary.telephoneNumber());
        node.put("emailAddress", summary.emailAddress());
        return node;
    }

    /** The party summary {@code node} holds; {@code null} if the node is absent or JSON null. */
    public static PartySummary partySummary(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        String identifier = Json.string(node, "identifier");
        String roleIdentifier = Json.string(node, "roleIdentifier");
        return new PartySummary(identifier == null ? null : new PartyIdentifier(identifier),
                roleIdentifier == null ? null : new PartyRoleIdentifier(roleIdentifier), Json.string(node, "name"),
                Json.string(node, "address"), Json.string(node, "telephoneNumber"),
                Json.string(node, "emailAddress"));
    }
}
