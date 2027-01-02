package dev.archetypes.example.persistence.party;

import dev.archetypes.common.UniqueIdentifier;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * The thing a preference type concerns (§4.22) is any {@link UniqueIdentifier}; this app names one by the simple name
 * of its record, the "kind", and so knows only the library's own identifier types.
 */
public final class Things {

    private static final Map<String, Function<String, UniqueIdentifier>> KINDS = Map.of(
            "PartyIdentifier", PartyIdentifier::new,
            "PartyRoleIdentifier", PartyRoleIdentifier::new,
            "ProductIdentifier", ProductIdentifier::new,
            "SerialNumber", SerialNumber::new,
            "BatchIdentifier", BatchIdentifier::new,
            "OrderIdentifier", OrderIdentifier::new,
            "OrderLineIdentifier", OrderLineIdentifier::new,
            "ReservationIdentifier", ReservationIdentifier::new,
            "CommunicationIdentifier", CommunicationIdentifier::new,
            "CustomerServiceCaseIdentifier", CustomerServiceCaseIdentifier::new);

    private Things() {}

    /** The identifier of that kind, if the kind is one of the library's. */
    public static Optional<UniqueIdentifier> of(String kind, String identifier) {
        return Optional.ofNullable(KINDS.get(kind)).map(make -> make.apply(identifier));
    }

    /** The kind {@code thing} is stored as, if it is one of the library's identifier types. */
    public static Optional<String> kindOf(UniqueIdentifier thing) {
        String kind = thing.getClass().getSimpleName();
        return of(kind, thing.identifier()).filter(thing::equals).map(same -> kind);
    }
}
