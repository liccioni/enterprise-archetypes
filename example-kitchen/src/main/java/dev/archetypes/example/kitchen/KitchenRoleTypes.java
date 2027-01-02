package dev.archetypes.example.kitchen;

/**
 * The names of the kitchen's people role types (Call 2) and of the responsibilities the kitchen reads. The types
 * themselves are seeded by the kitchen's migrations (db/kitchen V2) and looked up by these names: every kitchen app
 * has them, and a missing one is a configuration error.
 */
public final class KitchenRoleTypes {

    public static final String KITCHEN_MANAGER_NAME = "Kitchen manager";
    public static final String OPENING_CHEF_NAME = "Opening chef";
    public static final String CLOSING_CHEF_NAME = "Closing chef";

    /** The kitchen manager's optional responsibility that lets them sign a run off. */
    public static final String SIGN_OFF = "Sign off food-safety log";

    /** The chefs' mandatory responsibilities, each a check a checklist can hold. */
    public static final String CHECK_FRIDGE = "Check fridge";
    public static final String CHECK_FREEZER = "Check freezer";
    public static final String CHECK_HAND_WASH = "Check hand wash";
    public static final String CHECK_SURFACES = "Check surfaces";
    public static final String CHECK_BINS = "Check bins";

    private KitchenRoleTypes() {}
}
