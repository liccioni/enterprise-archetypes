package dev.archetypes.example.spring.inventory;

import dev.archetypes.inventory.CapacityManager;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * The app's {@link CapacityManager} beans, by bean name. A capacity manager is behaviour, not data, so
 * {@link JpaInventory} stores a service entry's capacity manager as the name of one of these beans and looks the bean
 * up again when it reads the entry. The app may have none.
 */
@Component
public class CapacityManagers {

    private final Map<String, CapacityManager> byName;

    CapacityManagers(Map<String, CapacityManager> byName) {
        this.byName = Map.copyOf(byName);
    }

    /**
     * The bean name of {@code manager}; {@code null} for none.
     *
     * @throws IllegalArgumentException if {@code manager} isn't one of the registered beans themselves: an equal
     *     instance isn't enough, since an unregistered one couldn't be found again
     */
    String nameOf(CapacityManager manager) {
        if (manager == null) {
            return null;
        }
        return byName.entrySet().stream()
                .filter(registered -> registered.getValue() == manager)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("§8.7 the capacity manager " + manager
                        + " isn't one of the app's CapacityManager beans, so it can't be stored"));
    }

    /**
     * The registered bean named {@code name}; {@code null} for none.
     *
     * @throws IllegalStateException if no bean of that name is registered any more
     */
    CapacityManager named(String name) {
        if (name == null) {
            return null;
        }
        CapacityManager manager = byName.get(name);
        if (manager == null) {
            throw new IllegalStateException("no CapacityManager bean named " + name + " is registered, though a"
                    + " stored service entry names it");
        }
        return manager;
    }
}
