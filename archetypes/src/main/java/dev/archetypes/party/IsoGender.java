package dev.archetypes.party;

/** A person's gender, based on ISO 5218 (§4.12). */
public enum IsoGender {
    MALE,
    FEMALE,
    /** The information hasn't been gathered. */
    NOT_KNOWN,
    /** The person has chosen not to give it. */
    NOT_SPECIFIED
}
