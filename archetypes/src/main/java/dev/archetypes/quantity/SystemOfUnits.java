package dev.archetypes.quantity;

import dev.archetypes.common.Preconditions;

/**
 * A set of related units defined by a standard (§10.6).
 *
 * @param nameOfSystem e.g. {@code SI}
 * @param nameOfStandardizationBody e.g. {@code BIPM}
 */
public record SystemOfUnits(String nameOfSystem, String nameOfStandardizationBody) {

    /** The International System of Units, maintained by the BIPM. */
    public static final SystemOfUnits SI = new SystemOfUnits("SI", "BIPM");

    public SystemOfUnits {
        Preconditions.requireNonBlank(nameOfSystem, "nameOfSystem");
        Preconditions.requireNonBlank(nameOfStandardizationBody, "nameOfStandardizationBody");
    }
}
