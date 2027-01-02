package dev.archetypes.example.spring.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.inventory.CapacityManager;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CapacityManagersTest {

    private final CapacityManager all = (delivery, at) -> true;
    private final CapacityManager none = (delivery, at) -> false;

    @Test
    void namesARegisteredManagerByItsBeanName() {
        CapacityManagers managers = new CapacityManagers(Map.of("all", all, "none", none));

        assertThat(managers.nameOf(all)).isEqualTo("all");
        assertThat(managers.nameOf(none)).isEqualTo("none");
        assertThat(managers.named("all")).isSameAs(all);
        assertThat(managers.named("none")).isSameAs(none);
    }

    @Test
    void noManagerHasNoName() {
        CapacityManagers managers = new CapacityManagers(Map.of());

        assertThat(managers.nameOf(null)).isNull();
        assertThat(managers.named(null)).isNull();
    }

    @Test
    void refusesAManagerThatIsNotOneOfTheRegisteredInstances() {
        CapacityManagers managers = new CapacityManagers(Map.of("all", all));
        CapacityManager lookalike = (delivery, at) -> true;

        assertThatThrownBy(() -> managers.nameOf(lookalike))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacity manager");
        assertThatThrownBy(() -> new CapacityManagers(Map.of()).nameOf(all))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNameNoLongerRegisteredCantBeRead() {
        CapacityManagers managers = new CapacityManagers(Map.of("all", all));

        assertThatThrownBy(() -> managers.named("yield"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("yield");
    }

    @Test
    void listsEveryManagerByNameWithItsDescription() {
        CapacityManagers managers = new CapacityManagers(Map.of("none", none, "twoWeeksAhead", new TwoWeeksAhead(14)));
        assertThat(managers.all()).containsExactly(
                new CapacityManagers.Named("none", "none"),
                new CapacityManagers.Named("twoWeeksAhead", "Puts a slot on sale 14 days before it starts"));
    }

    @Test
    void findsAManagerByName() {
        CapacityManagers managers = new CapacityManagers(Map.of("all", all));
        assertThat(managers.find("all")).containsSame(all);
        assertThat(managers.find("nobody")).isEmpty();
    }
}
