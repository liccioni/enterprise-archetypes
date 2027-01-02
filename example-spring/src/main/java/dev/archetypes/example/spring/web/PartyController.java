package dev.archetypes.example.spring.web;

import dev.archetypes.common.Preconditions;
import dev.archetypes.example.persistence.party.JpaPartyManager;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Parties (§4.4) and the orders they play a role in (§9.4), through {@link PartyManager} and {@link OrderManager}. */
@RestController
@RequestMapping("/api/parties")
class PartyController {

    private final PartyManager parties;
    private final OrderManager orders;
    private final JpaPartyManager allParties;
    private final PartyRelationshipManager relationships;

    PartyController(PartyManager parties, OrderManager orders, JpaPartyManager allParties,
            PartyRelationshipManager relationships) {
        this.parties = parties;
        this.orders = orders;
        this.allParties = allParties;
        this.relationships = relationships;
    }

    /**
     * With no parameters, every party as a table row; with {@code q}, the rows whose name contains the text, ignoring
     * case. Otherwise parties by exactly one of: a name (§4.4), or an identifier with the authority that issued it
     * (§4.7), since such identifiers are unique only per authority. {@code q} can't be combined with either.
     */
    @GetMapping
    List<?> find(@RequestParam(required = false) String q, @RequestParam(required = false) String name,
            @RequestParam(required = false) String registeredIdentifier,
            @RequestParam(required = false) String registrationAuthority) {
        if (q != null && (name != null || registeredIdentifier != null)) {
            throw new IllegalArgumentException("q can't be combined with name or registeredIdentifier");
        }
        if (q != null || (name == null && registeredIdentifier == null && registrationAuthority == null)) {
            String text = q == null ? "" : q.toLowerCase(Locale.ROOT);
            return allParties.allParties().stream()
                    .filter(party -> party.name().toLowerCase(Locale.ROOT).contains(text))
                    .map(party -> PartyRowView.of(party, relationships.rolesOf(party.id()).stream()
                            .map(role -> role.type().name()).toList()))
                    .toList();
        }
        if ((name == null) == (registeredIdentifier == null)) {
            throw new IllegalArgumentException("give exactly one of name or registeredIdentifier");
        }
        List<Party> found = name != null
                ? parties.findPartiesByName(Preconditions.requireNonBlank(name, "name"))
                : parties.findPartiesByRegisteredIdentifier(registeredIdentifier,
                        Objects.requireNonNull(registrationAuthority, "registrationAuthority"));
        return found.stream().map(PartyView::of).toList();
    }

    @GetMapping("/{id}")
    PartyView find(@PathVariable String id) {
        return parties.findPartyByPartyIdentifier(new PartyIdentifier(id)).map(PartyView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no party " + id));
    }

    @GetMapping("/{id}/orders")
    List<OrderView> orders(@PathVariable String id, @RequestParam PartySummaryRoleInOrder role) {
        return orders.findOrders(new PartyIdentifier(id), role).stream().map(OrderView::of).toList();
    }

    /** Deletes a party; its identifier is retired and never used again (§4.6). */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable String id) {
        if (!parties.deleteParty(new PartyIdentifier(id))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no party " + id);
        }
        return ResponseEntity.noContent().build();
    }

    /** Adds an address to a party (§4.13); the request has the shape of one of {@code POST}'s addresses. */
    @PostMapping("/{id}/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    PartyView addAddress(@PathVariable String id, @RequestBody NewParty.NewAddress request) {
        PartyIdentifier party = new PartyIdentifier(id);
        if (parties.findPartyByPartyIdentifier(party).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no party " + id);
        }
        return PartyView.of(parties.addAddress(party, NewParty.address(request)));
    }

    @PostMapping
    ResponseEntity<PartyView> add(@RequestBody NewParty request) {
        Party party = request.toParty();
        parties.addParty(party);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(party.id().identifier()).toUri();
        return ResponseEntity.created(location).body(PartyView.of(party));
    }
}
