package dev.archetypes.example.spring.persistence;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** JSON for the small library values more than one archetype's JSON holds: signatures, money and validity. */
public final class LibraryJson {

    private LibraryJson() {}

    /**
     * A signature as JSON.
     *
     * @throws IllegalArgumentException if it has an authentication: {@link dev.archetypes.party.PartyAuthentication}
     *     is the host app's own type and this app has none it knows how to store
     */
    public static ObjectNode signature(PartySignature signature) {
        if (signature.authentication() != null) {
            throw new IllegalArgumentException("can't store a signature's authentication, "
                    + signature.authentication().getClass().getName() + ": this app has no PartyAuthentication type");
        }
        ObjectNode node = Json.object();
        node.put("partyIdentifier", signature.partyIdentifier().identifier());
        Json.putInstant(node, "when", signature.when());
        node.put("reason", signature.reason());
        return node;
    }

    public static PartySignature signature(JsonNode node) {
        return new PartySignature(new PartyIdentifier(Json.requiredString(node, "partyIdentifier")),
                Json.instant(node, "when"), Json.string(node, "reason"), null);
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

    public static ObjectNode validity(ValidityPeriod validity) {
        ObjectNode node = Json.object();
        Json.putInstant(node, "validFrom", validity.validFrom());
        Json.putInstant(node, "validTo", validity.validTo());
        return node;
    }

    public static ValidityPeriod validity(JsonNode node) {
        return new ValidityPeriod(Json.instant(node, "validFrom"), Json.instant(node, "validTo"));
    }
}
