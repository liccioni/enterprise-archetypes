package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PropositionTest {

    private static Proposition p(String name, boolean value) {
        return new Proposition(name, value);
    }

    @Test
    @DisplayName("§12.13 a proposition has a name and a truth value")
    void hasNameAndValue() {
        assertThat(p("a", true).value()).isTrue();
        assertThatThrownBy(() -> p(" ", true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> p(null, true)).isInstanceOf(NullPointerException.class).hasMessage("name");
    }

    @Test
    @DisplayName("§12.9.1 AND, OR, XOR and NOT follow their truth tables")
    void truthTables() {
        boolean[] values = {false, true};
        for (boolean a : values) {
            for (boolean b : values) {
                assertThat(p("a", a).and(p("b", b)).value()).as("%s AND %s", a, b).isEqualTo(a && b);
                assertThat(p("a", a).or(p("b", b)).value()).as("%s OR %s", a, b).isEqualTo(a || b);
                assertThat(p("a", a).xor(p("b", b)).value()).as("%s XOR %s", a, b).isEqualTo(a ^ b);
            }
            assertThat(p("a", a).not().value()).isEqualTo(!a);
        }
        assertThat(p("a", true).xor(p("b", true)).value()).isFalse();
    }

    @Test
    @DisplayName("§12.13 a compound proposition is named after its parts")
    void compoundNames() {
        Proposition a = p("a", true);
        Proposition b = p("b", false);
        assertThat(a.and(b).name()).isEqualTo("(a AND b)");
        assertThat(a.or(b).name()).isEqualTo("(a OR b)");
        assertThat(a.xor(b).name()).isEqualTo("(a XOR b)");
        assertThat(a.not().name()).isEqualTo("NOT a");
        assertThat(a.and(b).not().name()).isEqualTo("NOT (a AND b)");
    }
}
