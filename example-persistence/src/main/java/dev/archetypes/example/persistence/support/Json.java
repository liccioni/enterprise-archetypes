package dev.archetypes.example.persistence.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Small helpers for the hand-written JSON the entities store (Decision 3). Library types never see Jackson: each
 * mapper builds and reads {@link JsonNode}s field by field.
 *
 * <p>Amounts are written as strings so their scale survives, and instants as ISO-8601 strings to the nanosecond.
 * A missing or {@code null} field reads back as {@code null}.
 */
public final class Json {

    private static final JsonMapper MAPPER = JsonMapper.shared();

    private Json() {}

    public static ObjectNode object() {
        return MAPPER.createObjectNode();
    }

    public static ArrayNode array() {
        return MAPPER.createArrayNode();
    }

    public static String write(JsonNode node) {
        return MAPPER.writeValueAsString(node);
    }

    public static JsonNode read(String json) {
        return MAPPER.readTree(Objects.requireNonNull(json, "json"));
    }

    /** {@code values} written in order by {@code writer}. */
    public static <T> ArrayNode array(List<T> values, Function<T, JsonNode> writer) {
        ArrayNode array = array();
        values.forEach(value -> array.add(writer.apply(value)));
        return array;
    }

    /** The elements of the array {@code node}, read in order by {@code reader}; empty if the field is absent. */
    public static <T> List<T> list(JsonNode node, Function<JsonNode, T> reader) {
        List<T> values = new ArrayList<>();
        if (node != null && !node.isNull() && !node.isMissingNode()) {
            node.forEach(element -> values.add(reader.apply(element)));
        }
        return values;
    }

    public static List<String> strings(JsonNode node) {
        return list(node, JsonNode::stringValue);
    }

    public static ArrayNode strings(List<String> values) {
        return array(values, value -> MAPPER.getNodeFactory().stringNode(value));
    }

    /** The field's string value, or {@code null} if it is absent or null. */
    public static String string(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.stringValue();
    }

    /** The field's string value; throws if it is absent or null. */
    public static String requiredString(JsonNode node, String field) {
        String value = string(node, field);
        if (value == null) {
            throw new NoSuchElementException("JSON has no " + field + ": " + node);
        }
        return value;
    }

    public static int integer(JsonNode node, String field) {
        return node.required(field).intValue();
    }

    public static boolean bool(JsonNode node, String field) {
        return node.required(field).booleanValue();
    }

    public static void putInstant(ObjectNode node, String field, Instant value) {
        node.put(field, value == null ? null : value.toString());
    }

    /** The field as an ISO-8601 instant, or null if absent; a malformed one is an {@link IllegalArgumentException}. */
    public static Instant instant(JsonNode node, String field) {
        String value = string(node, field);
        return value == null ? null : parseInstant(value, field);
    }

    /** The field as an ISO-8601 instant, which must be there. */
    public static Instant requiredInstant(JsonNode node, String field) {
        return parseInstant(requiredString(node, field), field);
    }

    private static Instant parseInstant(String value, String field) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " should be an ISO-8601 instant, e.g. 2027-01-01T00:00:00Z, but is "
                    + value, e);
        }
    }

    public static void putDecimal(ObjectNode node, String field, BigDecimal value) {
        node.put(field, value == null ? null : value.toString());
    }

    public static BigDecimal decimal(JsonNode node, String field) {
        String value = string(node, field);
        return value == null ? null : new BigDecimal(value);
    }
}
