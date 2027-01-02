package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Only a violation of the unique key named becomes a conflict; any other integrity failure stays what it was. */
class UniqueKeysTest {

    private static final KitchenConflictException CONFLICT = new KitchenConflictException("taken");

    @Test
    void theNamedKeyInTheCauseChainIsAConflict() {
        var e = new DataIntegrityViolationException("could not execute statement",
                new SQLIntegrityConstraintViolationException("Unique index or primary key violation: "
                        + "\"PUBLIC.UQ_KITCHEN_SITE_INDEX_1 ON PUBLIC.KITCHEN_SITE(PARTY_ID)\""));

        assertThat(UniqueKeys.conflictIf(e, "uq_kitchen_site", () -> CONFLICT)).isSameAs(CONFLICT);
    }

    @Test
    void anythingElseIsRethrownUnchanged() {
        var tooLong = new DataIntegrityViolationException("could not execute statement",
                new SQLIntegrityConstraintViolationException("Value too long for column \"NAME CHARACTER VARYING(200)\""));
        var noMessage = new DataIntegrityViolationException(null, new RuntimeException((String) null));

        assertThat(UniqueKeys.conflictIf(tooLong, "uq_kitchen_site", () -> CONFLICT)).isSameAs(tooLong);
        assertThat(UniqueKeys.conflictIf(noMessage, "uq_kitchen_site", () -> CONFLICT)).isSameAs(noMessage);
    }
}
