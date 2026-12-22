package dev.archetypes.example.spring.party;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.DerivedUnit;
import dev.archetypes.quantity.DerivedUnitTerm;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.SystemOfUnits;
import dev.archetypes.quantity.Unit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A party's preferences (§4.22) as the JSON in {@code party.preferences} (Phase 7y, Decision 2): each preference's
 * type with its options, the chosen option by name, and the weight with its whole unit, so units outside the book's
 * catalogue survive too.
 *
 * <p>A type's {@code thing} is any {@link UniqueIdentifier}; it is stored with the simple name of its record, so only
 * the library's own identifier types can be stored. A host's own identifier type is refused when written, rather
 * than read back as something else.
 */
final class PreferenceJson {

    private static final Map<String, Function<String, UniqueIdentifier>> THINGS = Map.of(
            "PartyIdentifier", PartyIdentifier::new,
            "PartyRoleIdentifier", PartyRoleIdentifier::new,
            "ProductIdentifier", ProductIdentifier::new,
            "SerialNumber", SerialNumber::new,
            "BatchIdentifier", BatchIdentifier::new,
            "OrderIdentifier", OrderIdentifier::new,
            "OrderLineIdentifier", OrderLineIdentifier::new,
            "ReservationIdentifier", ReservationIdentifier::new,
            "CommunicationIdentifier", CommunicationIdentifier::new,
            "CustomerServiceCaseIdentifier", CustomerServiceCaseIdentifier::new);

    private PreferenceJson() {}

    /**
     * The JSON for {@code preferences}, or {@code null} if there are none.
     *
     * @param owner the party's identifier, for the error message
     * @throws IllegalArgumentException if a preference type's thing is not one of the library's identifier types
     */
    static String toJson(List<Preference> preferences, String owner) {
        if (preferences.isEmpty()) {
            return null;
        }
        return Json.write(Json.array(preferences, preference -> preference(preference, owner)));
    }

    /** The preferences {@code json} holds; none if it is {@code null}. */
    static List<Preference> fromJson(String json) {
        return json == null ? List.of() : List.copyOf(Json.list(Json.read(json), PreferenceJson::preference));
    }

    private static ObjectNode preference(Preference preference, String owner) {
        ObjectNode node = Json.object();
        node.set("type", type(preference.type(), owner));
        node.put("option", preference.optionName());
        node.set("weight", preference.preferenceWeight() == null ? null : quantity(preference.preferenceWeight()));
        return node;
    }

    private static Preference preference(JsonNode node) {
        PreferenceType type = type(node.required("type"));
        String option = Json.requiredString(node, "option");
        JsonNode weight = node.get("weight");
        return new Preference(type, type.option(option).orElseThrow(() -> new IllegalStateException(
                "stored preference chooses " + option + ", which type " + type.name() + " doesn't offer")),
                weight == null || weight.isNull() ? null : quantity(weight));
    }

    private static ObjectNode type(PreferenceType type, String owner) {
        ObjectNode node = Json.object();
        node.put("name", type.name());
        node.put("description", type.description());
        node.set("options", Json.array(type.options(), option -> {
            ObjectNode optionNode = Json.object();
            optionNode.put("name", option.name());
            optionNode.put("description", option.description());
            return optionNode;
        }));
        UniqueIdentifier thing = type.thing();
        if (thing != null) {
            String kind = thing.getClass().getSimpleName();
            Function<String, UniqueIdentifier> make = THINGS.get(kind);
            if (make == null || !make.apply(thing.identifier()).equals(thing)) {
                throw new IllegalArgumentException("can't store preference type " + type.name() + " of party "
                        + owner + ": its thing is a " + thing.getClass().getName()
                        + ", not one of the library's identifier types");
            }
            ObjectNode thingNode = Json.object();
            thingNode.put("kind", kind);
            thingNode.put("identifier", thing.identifier());
            node.set("thing", thingNode);
        }
        return node;
    }

    private static PreferenceType type(JsonNode node) {
        List<PreferenceOption> options = Json.list(node.required("options"),
                option -> new PreferenceOption(Json.requiredString(option, "name"), Json.string(option, "description")));
        JsonNode thing = node.get("thing");
        return new PreferenceType(Json.requiredString(node, "name"), Json.string(node, "description"), options,
                thing == null || thing.isNull() ? null : thing(thing));
    }

    private static UniqueIdentifier thing(JsonNode node) {
        String kind = Json.requiredString(node, "kind");
        Function<String, UniqueIdentifier> make = THINGS.get(kind);
        if (make == null) {
            throw new IllegalStateException("stored preference thing is a " + kind
                    + ", not one of the library's identifier types");
        }
        return make.apply(Json.requiredString(node, "identifier"));
    }

    // ---- quantities ----

    private static ObjectNode quantity(Quantity quantity) {
        ObjectNode node = Json.object();
        Json.putDecimal(node, "amount", quantity.amount());
        node.set("unit", unit(quantity.metric()));
        return node;
    }

    private static Quantity quantity(JsonNode node) {
        return new Quantity(Json.decimal(node, "amount"), unit(node.required("unit")));
    }

    private static ObjectNode unit(Unit unit) {
        return switch (unit) {
            case BaseUnit base -> baseUnit(base);
            case DerivedUnit derived -> {
                ObjectNode node = Json.object();
                node.set("terms", Json.array(derived.terms(), term -> {
                    ObjectNode termNode = Json.object();
                    termNode.set("unit", baseUnit(term.unit()));
                    termNode.put("power", term.power());
                    return termNode;
                }));
                yield node;
            }
        };
    }

    private static Unit unit(JsonNode node) {
        JsonNode terms = node.get("terms");
        if (terms == null) {
            return baseUnit(node);
        }
        return new DerivedUnit(Json.list(terms,
                term -> new DerivedUnitTerm(baseUnit(term.required("unit")), Json.integer(term, "power"))));
    }

    private static ObjectNode baseUnit(BaseUnit unit) {
        ObjectNode node = Json.object();
        node.put("name", unit.name());
        node.put("symbol", unit.symbol());
        node.put("definition", unit.definition());
        SystemOfUnits system = unit.systemOfUnits();
        if (system != null) {
            ObjectNode systemNode = Json.object();
            systemNode.put("name", system.nameOfSystem());
            systemNode.put("standardizationBody", system.nameOfStandardizationBody());
            node.set("system", systemNode);
        }
        return node;
    }

    private static BaseUnit baseUnit(JsonNode node) {
        JsonNode system = node.get("system");
        return new BaseUnit(Json.requiredString(node, "name"), Json.string(node, "symbol"),
                Json.string(node, "definition"), system == null ? null : new SystemOfUnits(
                        Json.requiredString(system, "name"), Json.requiredString(system, "standardizationBody")));
    }
}
