package dev.archetypes.example.persistence.testing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

/**
 * Compares two library objects field by field, all the way down, since identity-equal types (a Party, a ProductType,
 * an Order) compare only their identifiers. Amounts compare by value, so {@code 2.50} and {@code 2.5} are the same
 * amount, as {@link dev.archetypes.money.Money#equals} has it.
 */
public final class FieldByField {

    private FieldByField() {}

    public static void assertSameFields(Object actual, Object expected) {
        assertThat(actual)
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(expected);
    }
}
