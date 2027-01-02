package dev.archetypes.example.spring.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CrmRoleTypes;
import dev.archetypes.crm.Routing;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.Party;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A communication to record in a case (§6.6), between roles by identifier. The addresses it goes from and to are the
 * supplier's and the client's first of the kind the {@code channel} names ({@link Channels}); it happens now, and was
 * started by the customer side if the supplier is a Customer or Customer agent, so the date it records is the date
 * received, otherwise the date sent. {@code previous} is the communication it follows on from; {@code routing} makes
 * it a hand-over between two representatives.
 */
record NewCommunication(
        String supplier,
        String client,
        List<String> participants,
        String channel,
        String content,
        String outcome,
        String previous,
        NewRouting routing) {

    /** Why a communication passes a case to another representative, and whether that is an escalation. */
    record NewRouting(String reason, @JsonProperty("isEscalation") boolean isEscalation) {}

    /** @throws NoSuchElementException if the supplier or client isn't a role, or its party isn't found */
    Communication toCommunication(PartyRelationshipManager roles, Instant when) {
        PartyRoleIdentifier supplierId = new PartyRoleIdentifier(Requests.required(supplier, "supplier"));
        PartyRoleIdentifier clientId = new PartyRoleIdentifier(Requests.required(client, "client"));
        PartyRole supplierRole = role(roles, supplierId);
        return new Communication(CommunicationIdentifier.random(), supplierId, clientId,
                participants == null ? Set.of() : participants.stream()
                        .map(PartyRoleIdentifier::new)
                        .collect(Collectors.toSet()),
                Channels.addressOf(party(roles, supplierId), channel),
                Channels.addressOf(party(roles, clientId), channel),
                when, CrmRoleTypes.isCustomerSide(supplierRole), content, outcome,
                previous == null ? null : new CommunicationIdentifier(previous),
                routing == null ? null : new Routing(routing.reason(), routing.isEscalation()),
                List.of());
    }

    private static PartyRole role(PartyRelationshipManager roles, PartyRoleIdentifier id) {
        return roles.findRole(id).orElseThrow(() -> new NoSuchElementException("no role " + id.identifier()));
    }

    private static Party party(PartyRelationshipManager roles, PartyRoleIdentifier id) {
        return roles.findPartyByPartyRoleIdentifier(id)
                .orElseThrow(() -> new NoSuchElementException("no role " + id.identifier()));
    }
}
