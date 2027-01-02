package dev.archetypes.example.spring.web;

import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.crm.JpaCustomerCommunicationManager;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Customer service cases (§6.6–6.7) through {@link JpaCustomerCommunicationManager}: opened, given threads,
 * communications, actions and outcomes, threads ended and cases closed, all as of now. Something the request names
 * that doesn't exist is a 404 ({@link CaseApiErrors}), a malformed request a 400, and a request the case's rules
 * refuse, such as a message to a closed case, a 409.
 */
@RestController
@RequestMapping("/api/cases")
class CaseController {

    private final JpaCustomerCommunicationManager crm;
    private final PartyRelationshipManager roles;
    private final PartyManager parties;
    private final CaseView.Names names;

    CaseController(JpaCustomerCommunicationManager crm, PartyRelationshipManager roles, PartyManager parties) {
        this.crm = crm;
        this.roles = roles;
        this.parties = parties;
        this.names = new CaseView.Names(roles, parties);
    }

    /** Cases newest first, or only those the role named raised. */
    @GetMapping
    List<CaseSummaryView> cases(@RequestParam(required = false) String raisedBy) {
        return crm.allCases().stream()
                .filter(serviceCase -> raisedBy == null || serviceCase.raisedBy().identifier().equals(raisedBy))
                .map(serviceCase -> CaseSummaryView.of(serviceCase, names))
                .toList();
    }

    @GetMapping("/{id}")
    CaseView serviceCase(@PathVariable String id) {
        CustomerServiceCaseIdentifier caseId = new CustomerServiceCaseIdentifier(id);
        return view(crm.findCase(caseId).orElseThrow(() -> new NoSuchElementException("no case " + id)));
    }

    @PostMapping
    ResponseEntity<CaseView> open(@RequestBody NewCase request) {
        CustomerServiceCase opened = crm.openCase(request.title(), request.briefDescription(),
                role(request.raisedBy(), "raisedBy"), role(request.caseManager(), "caseManager"), request.priority(),
                Requests.topic(request.topicName()), request.topicDescription(),
                Requests.required(request.first(), "first").toCommunication(roles, Instant.now()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(opened.id().identifier()).toUri();
        return ResponseEntity.created(location).body(view(opened));
    }

    @PostMapping("/{id}/threads")
    CaseView startThread(@PathVariable String id, @RequestBody NewThread request) {
        return view(crm.startNewThread(new CustomerServiceCaseIdentifier(id), Requests.topic(request.topicName()),
                request.briefDescription(),
                Requests.required(request.first(), "first").toCommunication(roles, Instant.now())));
    }

    @PostMapping("/{id}/threads/{topic}/communications")
    CaseView addCommunication(@PathVariable String id, @PathVariable String topic,
            @RequestBody NewCommunication request) {
        return view(crm.addCommunication(new CustomerServiceCaseIdentifier(id), topic,
                request.toCommunication(roles, Instant.now())));
    }

    @PostMapping("/{id}/communications/{communicationId}/actions")
    CaseView addAction(@PathVariable String id, @PathVariable String communicationId,
            @RequestBody NewAction request) {
        return view(crm.addAction(new CustomerServiceCaseIdentifier(id), new CommunicationIdentifier(communicationId),
                request.toAction(parties, Instant.now())));
    }

    @PostMapping("/{id}/communications/{communicationId}/actions/{index}/outcomes")
    CaseView recordOutcome(@PathVariable String id, @PathVariable String communicationId, @PathVariable int index,
            @RequestBody NewOutcome request) {
        return view(crm.recordOutcome(new CustomerServiceCaseIdentifier(id),
                new CommunicationIdentifier(communicationId), index, request.toOutcome()));
    }

    /** Ends the thread now; signed by the terminator, if the body names one. */
    @PostMapping("/{id}/threads/{topic}/end")
    CaseView endThread(@PathVariable String id, @PathVariable String topic,
            @RequestBody(required = false) NewThreadEnd request) {
        Instant now = Instant.now();
        return view(crm.endThread(new CustomerServiceCaseIdentifier(id), topic, now,
                signature(parties, request == null ? null : request.terminator(), now, null)));
    }

    /** Closes the case now, ending any thread still open. */
    @PostMapping("/{id}/close")
    CaseView close(@PathVariable String id) {
        return view(crm.closeCase(new CustomerServiceCaseIdentifier(id), Instant.now()));
    }

    /**
     * The signature of the party named, at {@code when}; null if none is named.
     *
     * @throws NoSuchElementException if no party has that identifier
     */
    static PartySignature signature(PartyManager parties, String partyId, Instant when, String reason) {
        if (partyId == null) {
            return null;
        }
        PartyIdentifier signer = new PartyIdentifier(partyId);
        if (parties.findPartyByPartyIdentifier(signer).isEmpty()) {
            throw new NoSuchElementException("no party " + partyId);
        }
        return new PartySignature(signer, when, reason, null);
    }

    private static PartyRoleIdentifier role(String id, String field) {
        return new PartyRoleIdentifier(Requests.required(id, field));
    }

    private CaseView view(CustomerServiceCase serviceCase) {
        return CaseView.of(serviceCase, names);
    }
}
