package dev.archetypes.example.persistence.support;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.List;

/**
 * Stores a list of strings, such as a name's middle names or an address's lines, as a JSON array in one column, so
 * a value inside an element collection can keep a list of its own (JPA doesn't nest collections).
 */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> values) {
        return Json.write(Json.strings(values == null ? List.of() : values));
    }

    @Override
    public List<String> convertToEntityAttribute(String column) {
        return column == null ? List.of() : List.copyOf(Json.strings(Json.read(column)));
    }
}
