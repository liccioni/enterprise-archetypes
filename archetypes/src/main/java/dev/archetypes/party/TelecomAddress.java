package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.Objects;

/**
 * A telephone, fax or similar number (§4.10.2). Only {@code number} is mandatory.
 *
 * @param countryCode international dialling code without the "+", e.g. {@code "44"}; nullable
 * @param nationalDirectDialingPrefix e.g. {@code "0"}; nullable
 * @param areaCode nullable
 * @param number mandatory
 * @param extension nullable
 * @param physicalType e.g. "mobile", "fax"; nullable
 * @param validity when the address applies
 */
public record TelecomAddress(
        String countryCode,
        String nationalDirectDialingPrefix,
        String areaCode,
        String number,
        String extension,
        String physicalType,
        ValidityPeriod validity)
        implements Address {

    public TelecomAddress {
        Preconditions.requireNullOrNonBlank(countryCode, "countryCode");
        Preconditions.requireNullOrNonBlank(nationalDirectDialingPrefix, "nationalDirectDialingPrefix");
        Preconditions.requireNullOrNonBlank(areaCode, "areaCode");
        Preconditions.requireNonBlank(number, "number");
        Preconditions.requireNullOrNonBlank(extension, "extension");
        Preconditions.requireNullOrNonBlank(physicalType, "physicalType");
        Objects.requireNonNull(validity, "validity");
    }

    /** A number valid always. */
    public TelecomAddress(
            String countryCode,
            String nationalDirectDialingPrefix,
            String areaCode,
            String number,
            String extension,
            String physicalType) {
        this(countryCode, nationalDirectDialingPrefix, areaCode, number, extension, physicalType,
                ValidityPeriod.ALWAYS);
    }

    /** The number as dialled, e.g. {@code "+44 (0) 20 79460000 ext. 12"}. */
    @Override
    public String address() {
        StringBuilder text = new StringBuilder();
        if (countryCode != null) {
            text.append('+').append(countryCode).append(' ');
        }
        if (nationalDirectDialingPrefix != null) {
            text.append('(').append(nationalDirectDialingPrefix).append(") ");
        }
        if (areaCode != null) {
            text.append(areaCode).append(' ');
        }
        text.append(number);
        if (extension != null) {
            text.append(" ext. ").append(extension);
        }
        return text.toString();
    }
}
