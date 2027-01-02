package dev.archetypes.example.spring.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.archetypes.crm.Action;
import dev.archetypes.crm.ActionStatus;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationThread;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.Outcome;
import dev.archetypes.crm.Routing;
import dev.archetypes.example.persistence.web.AddressView;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * A customer service case as the API shows it (§6.6–6.7): its threads in the order started, each thread's
 * communications in the order recorded, and each communication's actions in the order added. Roles are shown with
 * their type and the party playing them; signatures with the signing party's name.
 */
record CaseView(
        String id,
        String title,
        String briefDescription,
        String priority,
        RoleRef raisedBy,
        RoleRef caseManager,
        boolean open,
        Instant start,
        Instant end,
        List<ThreadView> threads) {

    /** A role: its identifier and type, and the party playing it by identifier and name. */
    record RoleRef(String id, String type, String partyId, String partyName) {}

    record ThreadView(
            String topicName,
            String briefDescription,
            boolean open,
            Instant start,
            Instant end,
            SignatureView terminator,
            List<CommunicationView> communications) {}

    /**
     * A communication: {@code from} and {@code to} are its addresses as one line each; exactly one of
     * {@code dateSent} (a representative started it) and {@code dateReceived} (the customer side did) is set.
     */
    record CommunicationView(
            String id,
            RoleRef supplier,
            RoleRef client,
            List<RoleRef> participants,
            String from,
            String to,
            Instant dateSent,
            Instant dateReceived,
            boolean initiatedByCustomerSide,
            String content,
            String outcome,
            String previous,
            RoutingView routing,
            List<ActionView> actions) {}

    record RoutingView(String reason, @JsonProperty("isEscalation") boolean isEscalation) {}

    record ActionView(
            String description,
            String reason,
            ActionStatus status,
            Instant start,
            Instant end,
            SignatureView initiator,
            List<SignatureView> approvers,
            List<OutcomeView> possibleOutcomes,
            List<OutcomeView> actualOutcomes) {}

    record OutcomeView(String description, String reason) {}

    record SignatureView(String partyId, String partyName, Instant when, String reason) {}

    /**
     * Finds the roles and parties a case names. A role or party the case names that can't be found is a stored case
     * that no longer resolves, a server fault, so {@link IllegalStateException}.
     */
    record Names(PartyRelationshipManager roles, PartyManager parties) {

        RoleRef role(PartyRoleIdentifier id) {
            PartyRole role = roles.findRole(id)
                    .orElseThrow(() -> new IllegalStateException("no role " + id.identifier()));
            return new RoleRef(id.identifier(), role.type().name(), role.party().identifier(), partyName(role.party()));
        }

        String partyName(PartyIdentifier id) {
            return parties.findPartyByPartyIdentifier(id).map(Party::name)
                    .orElseThrow(() -> new IllegalStateException("no party " + id.identifier()));
        }
    }

    static CaseView of(CustomerServiceCase serviceCase, Names names) {
        return new CaseView(serviceCase.id().identifier(), serviceCase.title(), serviceCase.briefDescription(),
                serviceCase.priority(), names.role(serviceCase.raisedBy()), names.role(serviceCase.caseManager()),
                serviceCase.isOpen(), serviceCase.start(), serviceCase.end(),
                serviceCase.threads().stream().map(thread -> thread(thread, names)).toList());
    }

    private static ThreadView thread(CommunicationThread thread, Names names) {
        return new ThreadView(thread.topicName(), thread.briefDescription(), thread.isOpen(), thread.start(),
                thread.end(), signature(thread.terminator(), names),
                thread.communications().stream().map(c -> communication(c, names)).toList());
    }

    private static CommunicationView communication(Communication c, Names names) {
        Routing routing = c.routing();
        return new CommunicationView(c.id().identifier(), names.role(c.supplier()), names.role(c.client()),
                c.participants().stream()
                        .sorted(Comparator.comparing(PartyRoleIdentifier::identifier))
                        .map(names::role)
                        .toList(),
                AddressView.text(c.fromAddress()), AddressView.text(c.toAddress()),
                c.dateSent().orElse(null), c.dateReceived().orElse(null), c.initiatedByCustomerSide(), c.content(),
                c.outcome(), c.previous() == null ? null : c.previous().identifier(),
                routing == null ? null : new RoutingView(routing.reason(), routing.isEscalation()),
                c.actions().stream().map(a -> action(a, names)).toList());
    }

    private static ActionView action(Action action, Names names) {
        return new ActionView(action.description(), action.reason(), action.status(), action.start(), action.end(),
                signature(action.initiator(), names),
                action.approvers().stream().map(s -> signature(s, names)).toList(),
                action.possibleOutcomes().stream().map(CaseView::outcome).toList(),
                action.actualOutcomes().stream().map(CaseView::outcome).toList());
    }

    private static OutcomeView outcome(Outcome outcome) {
        return new OutcomeView(outcome.description(), outcome.reason());
    }

    private static SignatureView signature(PartySignature signature, Names names) {
        return signature == null ? null : new SignatureView(signature.partyIdentifier().identifier(),
                names.partyName(signature.partyIdentifier()), signature.when(), signature.reason());
    }
}
