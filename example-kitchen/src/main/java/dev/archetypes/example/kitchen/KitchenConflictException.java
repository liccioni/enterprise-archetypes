package dev.archetypes.example.kitchen;

/** A request the kitchen's current state won't allow, such as a second checklist of a name at a site: a 409. */
public class KitchenConflictException extends RuntimeException {

    public KitchenConflictException(String message) {
        super(message);
    }
}
