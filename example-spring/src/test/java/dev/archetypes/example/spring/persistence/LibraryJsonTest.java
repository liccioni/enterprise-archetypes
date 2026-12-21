package dev.archetypes.example.spring.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LibraryJsonTest {

    private static final Instant FROM = Instant.parse("2026-06-01T00:00:00.000000001Z");
    private static final Instant TO = Instant.parse("2026-09-01T00:00:00Z");

    private static ValidityPeriod roundTrip(ValidityPeriod validity) {
        return LibraryJson.validity(Json.read(Json.write(LibraryJson.validity(validity))));
    }

    @Test
    void aValidityRoundTripsWithEitherEndOpen() {
        for (ValidityPeriod validity : List.of(ValidityPeriod.between(FROM, TO), ValidityPeriod.from(FROM),
                new ValidityPeriod(null, TO), ValidityPeriod.ALWAYS)) {
            assertThat(roundTrip(validity)).isEqualTo(validity);
        }
    }

    @Test
    void anOpenEndIsWrittenAsNull() {
        assertThat(Json.write(LibraryJson.validity(ValidityPeriod.from(FROM))))
                .isEqualTo("{\"validFrom\":\"2026-06-01T00:00:00.000000001Z\",\"validTo\":null}");
    }
}
