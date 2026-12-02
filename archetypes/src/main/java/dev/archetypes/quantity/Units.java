package dev.archetypes.quantity;

/**
 * The units the book names: the seven SI base units (§10.7), the man-hour (§10.9), and {@link #ONE} for
 * dimensionless results such as m ÷ m. Definitions are short descriptions, not the BIPM's formal ones.
 */
public final class Units {

    public static final BaseUnit METER = si("meter", "m", "SI base unit of length");
    public static final BaseUnit KILOGRAM = si("kilogram", "kg", "SI base unit of mass");
    public static final BaseUnit SECOND = si("second", "s", "SI base unit of time");
    public static final BaseUnit AMPERE = si("ampere", "A", "SI base unit of electric current");
    public static final BaseUnit KELVIN = si("kelvin", "K", "SI base unit of thermodynamic temperature");
    public static final BaseUnit MOLE = si("mole", "mol", "SI base unit of amount of substance");
    public static final BaseUnit CANDELA = si("candela", "cd", "SI base unit of luminous intensity");

    /** The work of one person for one hour; no symbol and no system of units (§10.9). */
    public static final BaseUnit MAN_HOUR =
            new BaseUnit("man-hour", null, "the work of one person for one hour", null);

    /** The unit of a pure number, such as the ratio of two lengths. Never appears as a derived unit's term. */
    public static final BaseUnit ONE = new BaseUnit("one", null, "a dimensionless number", null);

    private Units() {}

    private static BaseUnit si(String name, String symbol, String definition) {
        return new BaseUnit(name, symbol, definition, SystemOfUnits.SI);
    }
}
