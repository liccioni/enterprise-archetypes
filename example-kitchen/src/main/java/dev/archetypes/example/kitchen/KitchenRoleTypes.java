package dev.archetypes.example.kitchen;

import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.Set;

/**
 * The kitchen's people role types (Call 2), each defined in one place, because the store refuses a second, different
 * definition of a name. {@link #KITCHEN_MANAGER} is defined in every kitchen app once it is ready (with the
 * directory's types), as sign-off reads its requirement. The chefs' types are the demo's: an app defines its own
 * check standards through the roles API, and the demo runner defines these.
 */
public final class KitchenRoleTypes {

    public static final String KITCHEN_MANAGER_NAME = "Kitchen manager";
    public static final String OPENING_CHEF_NAME = "Opening chef";
    public static final String CLOSING_CHEF_NAME = "Closing chef";

    /** The optional responsibility that lets a kitchen manager sign a run off. */
    public static final String SIGN_OFF = "Sign off food-safety log";

    /** Signing a run off; it needs {@code foodSafetyLevel >= 2} among the signer's capabilities. */
    public static final Responsibility SIGN_OFF_LOG = new Responsibility(SIGN_OFF, "reviews and signs a run", null,
            rules("food safety trained", "foodSafetyLevel >= 2"));

    public static final PartyRoleType KITCHEN_MANAGER = new PartyRoleType(KITCHEN_MANAGER_NAME,
            "runs the kitchen and signs off its logs", person(), null, Set.of(), Set.of(SIGN_OFF_LOG));

    public static final Responsibility CHECK_FRIDGE = new Responsibility("Check fridge",
            "the fridge is at or below 5C", rules("fridge cold", "fridgeTemp <= 5"), null);
    public static final Responsibility CHECK_FREEZER = new Responsibility("Check freezer",
            "the freezer is at or below -18C", rules("freezer cold", "freezerTemp <= -18"), null);
    public static final Responsibility CHECK_HAND_WASH = new Responsibility("Check hand wash",
            "the hand-wash station is stocked", rules("hand wash stocked", "handWashStocked"), null);
    public static final Responsibility CHECK_SURFACES = new Responsibility("Check surfaces",
            "the work surfaces are sanitised", rules("surfaces sanitised", "surfacesSanitised"), null);
    public static final Responsibility CHECK_BINS = new Responsibility("Check bins", "the bins are emptied",
            rules("bins emptied", "binsEmptied"), null);

    public static final PartyRoleType OPENING_CHEF = new PartyRoleType(OPENING_CHEF_NAME,
            "opens the kitchen and runs the opening checks", person(), null,
            Set.of(CHECK_FRIDGE, CHECK_FREEZER, CHECK_HAND_WASH), Set.of());

    public static final PartyRoleType CLOSING_CHEF = new PartyRoleType(CLOSING_CHEF_NAME,
            "closes the kitchen and runs the closing checks", person(), null,
            Set.of(CHECK_FRIDGE, CHECK_SURFACES, CHECK_BINS), Set.of());

    private KitchenRoleTypes() {}

    private static Set<PartyRoleConstraint> person() {
        return Set.of(new PartyRoleConstraint(PartyKind.PERSON));
    }

    private static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }
}
