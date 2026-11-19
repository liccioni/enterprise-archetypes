package dev.archetypes.party;

import dev.archetypes.common.Country;
import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A physical location (§4.10.1).
 *
 * <p>The book's ISOCountryCode is stood in for by {@link Country} until the Money archetype exists.
 *
 * @param addressLines at least one, in order
 * @param city nullable
 * @param regionOrState nullable
 * @param zipOrPostCode nullable
 * @param country mandatory
 * @param validity when the address applies
 */
public record GeographicAddress(
        List<String> addressLines,
        String city,
        String regionOrState,
        String zipOrPostCode,
        Country country,
        ValidityPeriod validity)
        implements Address {

    public GeographicAddress {
        Objects.requireNonNull(addressLines, "addressLines");
        addressLines = List.copyOf(addressLines);
        if (addressLines.isEmpty()) {
            throw new IllegalArgumentException("addressLines must have at least one line");
        }
        addressLines.forEach(line -> Preconditions.requireNonBlank(line, "addressLines"));
        Preconditions.requireNullOrNonBlank(city, "city");
        Preconditions.requireNullOrNonBlank(regionOrState, "regionOrState");
        Preconditions.requireNullOrNonBlank(zipOrPostCode, "zipOrPostCode");
        Objects.requireNonNull(country, "country");
        Objects.requireNonNull(validity, "validity");
    }

    /** An address valid always. */
    public GeographicAddress(
            List<String> addressLines, String city, String regionOrState, String zipOrPostCode, Country country) {
        this(addressLines, city, regionOrState, zipOrPostCode, country, ValidityPeriod.ALWAYS);
    }

    @Override
    public String address() {
        List<String> parts = new ArrayList<>(addressLines);
        for (String part : new String[] {city, regionOrState, zipOrPostCode, country.name()}) {
            if (part != null) {
                parts.add(part);
            }
        }
        return String.join(", ", parts);
    }
}
