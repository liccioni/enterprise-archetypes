package dev.archetypes.example.persistence.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class StringListConverterTest {

    private final StringListConverter converter = new StringListConverter();

    @Test
    void aListRoundTripsInOrder() {
        String column = converter.convertToDatabaseColumn(List.of("Mary", "Anne"));

        assertThat(column).isEqualTo("[\"Mary\",\"Anne\"]");
        assertThat(converter.convertToEntityAttribute(column)).containsExactly("Mary", "Anne");
    }

    @Test
    void noListIsStoredAsAnEmptyArray() {
        assertThat(converter.convertToDatabaseColumn(null)).isEqualTo("[]");
    }

    @Test
    void aNullColumnReadsAsAnEmptyList() {
        assertThat(converter.convertToEntityAttribute(null)).isEmpty();
    }
}
