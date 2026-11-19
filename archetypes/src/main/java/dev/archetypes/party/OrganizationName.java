package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.Objects;

/**
 * A name for an organization (§4.18).
 *
 * @param name the name
 * @param use what the name is used for, e.g. "trading"; nullable
 * @param validity when the name applies
 */
public record OrganizationName(String name, String use, ValidityPeriod validity) {

    public OrganizationName {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(use, "use");
        Objects.requireNonNull(validity, "validity");
    }

    /** A name with no particular use, valid always. */
    public static OrganizationName of(String name) {
        return new OrganizationName(name, null, ValidityPeriod.ALWAYS);
    }
}
