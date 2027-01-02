package dev.archetypes.example.persistence.support;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.party.AppAuthentication;
import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import dev.archetypes.party.Address;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * JSON for the small library values more than one archetype's JSON holds: signatures, money, party summaries and
 * addresses.
 */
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

    /**
     * An address as JSON: its {@code kind} ({@code GEOGRAPHIC}, {@code TELECOM}, {@code EMAIL} or {@code WEB_PAGE}, as
     * {@code party_address.kind} names them), its validity and the kind's own fields; a geographic address keeps its
     * whole country.
     */
    public static ObjectNode address(Address address) {
        ObjectNode node = Json.object();
        node.put("kind", switch (address) {
            case GeographicAddress a -> "GEOGRAPHIC";
            case TelecomAddress a -> "TELECOM";
            case EmailAddress a -> "EMAIL";
            case WebPageAddress a -> "WEB_PAGE";
        });
        Json.putInstant(node, "validFrom", address.validity().validFrom());
        Json.putInstant(node, "validTo", address.validity().validTo());
        switch (address) {
            case GeographicAddress a -> {
                node.set("addressLines", Json.strings(a.addressLines()));
                node.put("city", a.city());
                node.put("regionOrState", a.regionOrState());
                node.put("zipOrPostCode", a.zipOrPostCode());
                IsoCountryCode country = a.country();
                ObjectNode countryNode = node.putObject("country");
                countryNode.put("alpha2Code", country.alpha2Code());
                countryNode.put("shortName", country.shortName());
                countryNode.put("alpha3Code", country.alpha3Code());
                countryNode.put("numericCode", country.numericCode());
                countryNode.put("officialName", country.officialName());
                countryNode.put("description", country.description());
            }
            case TelecomAddress a -> {
                node.put("countryCode", a.countryCode());
                node.put("nationalDirectDialingPrefix", a.nationalDirectDialingPrefix());
                node.put("areaCode", a.areaCode());
                node.put("number", a.number());
                node.put("extension", a.extension());
                node.put("physicalType", a.physicalType());
            }
            case EmailAddress a -> node.put("emailAddress", a.emailAddress());
            case WebPageAddress a -> node.put("url", a.url());
        }
        return node;
    }

    /**
     * The address {@code node} holds.
     *
     * @throws IllegalArgumentException if its kind is none of the four
     */
    public static Address address(JsonNode node) {
        ValidityPeriod validity = new ValidityPeriod(Json.instant(node, "validFrom"), Json.instant(node, "validTo"));
        String kind = Json.requiredString(node, "kind");
        return switch (kind) {
            case "GEOGRAPHIC" -> {
                JsonNode country = node.required("country");
                yield new GeographicAddress(Json.strings(node.get("addressLines")), Json.string(node, "city"),
                        Json.string(node, "regionOrState"), Json.string(node, "zipOrPostCode"),
                        new IsoCountryCode(Json.requiredString(country, "alpha2Code"),
                                Json.requiredString(country, "shortName"), Json.string(country, "alpha3Code"),
                                Json.string(country, "numericCode"), Json.string(country, "officialName"),
                                Json.string(country, "description")),
                        validity);
            }
            case "TELECOM" -> new TelecomAddress(Json.string(node, "countryCode"),
                    Json.string(node, "nationalDirectDialingPrefix"), Json.string(node, "areaCode"),
                    Json.requiredString(node, "number"), Json.string(node, "extension"),
                    Json.string(node, "physicalType"), validity);
            case "EMAIL" -> new EmailAddress(Json.requiredString(node, "emailAddress"), validity);
            case "WEB_PAGE" -> new WebPageAddress(Json.requiredString(node, "url"), validity);
            default -> throw new IllegalArgumentException("unknown address kind " + kind);
        };
    }
}
