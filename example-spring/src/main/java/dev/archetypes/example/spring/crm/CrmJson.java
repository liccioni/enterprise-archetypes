package dev.archetypes.example.spring.crm;

import dev.archetypes.crm.Action;
import dev.archetypes.crm.ActionStatus;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CommunicationThread;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.crm.Outcome;
import dev.archetypes.crm.Routing;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.support.LibraryJson;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.util.HashSet;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * JSON for a whole customer service case: its threads, their communications, and the communications' actions and
 * outcomes (Phase 7v part 2 plan, Decisions 1 and 6). Signatures and addresses go through {@link LibraryJson}; a
 * communication's participants are written sorted by identifier.
 */
final class CrmJson {

    private CrmJson() {}

    static ObjectNode serviceCase(CustomerServiceCase serviceCase) {
        ObjectNode node = Json.object();
        node.put("id", serviceCase.id().identifier());
        node.put("title", serviceCase.title());
        node.put("briefDescription", serviceCase.briefDescription());
        node.put("raisedBy", serviceCase.raisedBy().identifier());
        node.put("caseManager", serviceCase.caseManager().identifier());
        node.put("priority", serviceCase.priority());
        Json.putInstant(node, "start", serviceCase.start());
        Json.putInstant(node, "end", serviceCase.end());
        node.set("threads", Json.array(serviceCase.threads(), CrmJson::thread));
        return node;
    }

    static CustomerServiceCase serviceCase(JsonNode node) {
        return new CustomerServiceCase(new CustomerServiceCaseIdentifier(Json.requiredString(node, "id")),
                Json.requiredString(node, "title"), Json.string(node, "briefDescription"),
                role(node, "raisedBy"), role(node, "caseManager"), Json.requiredString(node, "priority"),
                Json.instant(node, "start"), Json.instant(node, "end"),
                Json.list(node.get("threads"), CrmJson::thread));
    }

    private static ObjectNode thread(CommunicationThread thread) {
        ObjectNode node = Json.object();
        node.put("topicName", thread.topicName());
        node.put("briefDescription", thread.briefDescription());
        Json.putInstant(node, "start", thread.start());
        Json.putInstant(node, "end", thread.end());
        node.set("terminator", thread.terminator() == null ? null : LibraryJson.signature(thread.terminator()));
        node.set("communications", Json.array(thread.communications(), CrmJson::communication));
        return node;
    }

    private static CommunicationThread thread(JsonNode node) {
        return new CommunicationThread(Json.requiredString(node, "topicName"), Json.string(node, "briefDescription"),
                Json.instant(node, "start"), Json.instant(node, "end"), signature(node.path("terminator")),
                Json.list(node.get("communications"), CrmJson::communication));
    }

    private static ObjectNode communication(Communication communication) {
        ObjectNode node = Json.object();
        node.put("id", communication.id().identifier());
        node.put("supplier", communication.supplier().identifier());
        node.put("client", communication.client().identifier());
        node.set("participants", Json.strings(communication.participants().stream()
                .map(PartyRoleIdentifier::identifier)
                .sorted()
                .toList()));
        node.set("fromAddress", LibraryJson.address(communication.fromAddress()));
        node.set("toAddress", LibraryJson.address(communication.toAddress()));
        Json.putInstant(node, "when", communication.when());
        node.put("initiatedByCustomerSide", communication.initiatedByCustomerSide());
        node.put("content", communication.content());
        node.put("outcome", communication.outcome());
        node.put("previous", communication.previous() == null ? null : communication.previous().identifier());
        Routing routing = communication.routing();
        if (routing == null) {
            node.putNull("routing");
        } else {
            ObjectNode routingNode = node.putObject("routing");
            routingNode.put("reason", routing.reason());
            routingNode.put("isEscalation", routing.isEscalation());
        }
        node.set("actions", Json.array(communication.actions(), CrmJson::action));
        return node;
    }

    private static Communication communication(JsonNode node) {
        String previous = Json.string(node, "previous");
        JsonNode routing = node.path("routing");
        return new Communication(new CommunicationIdentifier(Json.requiredString(node, "id")),
                role(node, "supplier"), role(node, "client"),
                new HashSet<>(Json.list(node.get("participants"), p -> new PartyRoleIdentifier(p.stringValue()))),
                LibraryJson.address(node.required("fromAddress")), LibraryJson.address(node.required("toAddress")),
                Json.instant(node, "when"), Json.bool(node, "initiatedByCustomerSide"),
                Json.requiredString(node, "content"), Json.string(node, "outcome"),
                previous == null ? null : new CommunicationIdentifier(previous),
                absent(routing) ? null
                        : new Routing(Json.requiredString(routing, "reason"), Json.bool(routing, "isEscalation")),
                Json.list(node.get("actions"), CrmJson::action));
    }

    private static ObjectNode action(Action action) {
        ObjectNode node = Json.object();
        node.put("description", action.description());
        node.put("reason", action.reason());
        node.put("status", action.status().name());
        Json.putInstant(node, "start", action.start());
        Json.putInstant(node, "end", action.end());
        node.set("initiator", action.initiator() == null ? null : LibraryJson.signature(action.initiator()));
        node.set("approvers", Json.array(action.approvers(), LibraryJson::signature));
        node.set("possibleOutcomes", Json.array(action.possibleOutcomes(), CrmJson::outcome));
        node.set("actualOutcomes", Json.array(action.actualOutcomes(), CrmJson::outcome));
        return node;
    }

    private static Action action(JsonNode node) {
        return new Action(Json.requiredString(node, "description"), Json.string(node, "reason"),
                ActionStatus.valueOf(Json.requiredString(node, "status")), Json.instant(node, "start"),
                Json.instant(node, "end"), signature(node.path("initiator")),
                Json.list(node.get("approvers"), LibraryJson::signature),
                Json.list(node.get("possibleOutcomes"), CrmJson::outcome),
                Json.list(node.get("actualOutcomes"), CrmJson::outcome));
    }

    private static ObjectNode outcome(Outcome outcome) {
        ObjectNode node = Json.object();
        node.put("description", outcome.description());
        node.put("reason", outcome.reason());
        node.set("approvers", Json.array(outcome.approvers(), LibraryJson::signature));
        return node;
    }

    private static Outcome outcome(JsonNode node) {
        return new Outcome(Json.requiredString(node, "description"), Json.string(node, "reason"),
                Json.list(node.get("approvers"), LibraryJson::signature));
    }

    private static PartyRoleIdentifier role(JsonNode node, String field) {
        return new PartyRoleIdentifier(Json.requiredString(node, field));
    }

    /** The signature {@code node} holds; {@code null} if it is absent or JSON null. */
    private static PartySignature signature(JsonNode node) {
        return absent(node) ? null : LibraryJson.signature(node);
    }

    /** Whether {@code node} holds no object: it is JSON null, or the field is absent. */
    private static boolean absent(JsonNode node) {
        return !node.isObject();
    }
}
