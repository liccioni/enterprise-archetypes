package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.RunEntity;
import org.springframework.stereotype.Component;

/** Until alerts exist (Task 4), a failed run tells no one. */
@Component
class NoKitchenEvents implements KitchenEvents {

    @Override
    public void runFailed(RunEntity run) {
        // Nothing yet: alerts replace this.
    }
}
