package dev.archetypes.example.kitchen;

import dev.archetypes.example.kitchen.store.RunEntity;

/** What the kitchen does when something happens that someone should hear about. */
public interface KitchenEvents {

    /** A run was stored with at least one failed check. It runs in the recording's transaction. */
    void runFailed(RunEntity run);
}
