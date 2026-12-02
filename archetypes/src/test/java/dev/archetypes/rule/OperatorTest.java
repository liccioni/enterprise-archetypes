package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OperatorTest {

    @Test
    @DisplayName("§12.12 operators are the four Boolean operators and six quantifiers")
    void fourBooleanOperatorsAndSixQuantifiers() {
        assertThat(Operator.values()).hasSize(10);
        assertThat(Operator.NOT.arity()).isEqualTo(1);
        assertThat(Arrays.stream(Operator.values()).filter(o -> o != Operator.NOT))
                .allMatch(o -> o.arity() == 2);
        assertThat(Arrays.stream(Operator.values()).filter(Operator::isQuantifier))
                .containsExactlyInAnyOrder(Operator.EQUAL_TO, Operator.NOT_EQUAL_TO, Operator.GREATER_THAN,
                        Operator.LESS_THAN, Operator.GREATER_THAN_OR_EQUAL_TO, Operator.LESS_THAN_OR_EQUAL_TO);
    }

    @Test
    @DisplayName("§12.12 operators read the book's names")
    void readsBookNames() {
        assertThat(Operator.fromBookName("LESSTHANOREQUALTO")).isEqualTo(Operator.LESS_THAN_OR_EQUAL_TO);
        assertThat(Operator.EQUAL_TO.bookName()).isEqualTo("EQUALTO");
        for (Operator operator : Operator.values()) {
            assertThat(Operator.fromBookName(operator.bookName())).isEqualTo(operator);
        }
        assertThatThrownBy(() -> Operator.fromBookName("PLUS"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PLUS");
    }
}
