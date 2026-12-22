package dev.archetypes.example.spring.web;

import dev.archetypes.common.Preconditions;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Parties (§4.4) and the orders they play a role in (§9.4), through {@link PartyManager} and {@link OrderManager}. */
@RestController
@RequestMapping("/api/parties")
class PartyController {

    private final PartyManager parties;
    private final OrderManager orders;

    PartyController(PartyManager parties, OrderManager orders) {
        this.parties = parties;
        this.orders = orders;
    }

    @GetMapping
    List<PartyView> findByName(@RequestParam String name) {
        Preconditions.requireNonBlank(name, "name");
        return parties.findPartiesByName(name).stream().map(PartyView::of).toList();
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

    @PostMapping
    ResponseEntity<PartyView> add(@RequestBody NewParty request) {
        Party party = request.toParty();
        parties.addParty(party);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(party.id().identifier()).toUri();
        return ResponseEntity.created(location).body(PartyView.of(party));
    }

    /**
     * A party to add: a {@code PERSON} with a family name and perhaps a given name, or an {@code ORGANIZATION} with a
     * name; either may have a description. The server picks the identifier.
     */
    record NewParty(String kind, String name, String givenName, String familyName, String description) {

        /** V1's column sizes: {@code party_organization_name.name}, {@code party_person_name.*}, {@code party.description}. */
        static final int MAX_NAME = 500;
        static final int MAX_PERSON_NAME_PART = 200;
        static final int MAX_DESCRIPTION = 2000;

        Party toParty() {
            atMost(name, MAX_NAME, "name");
            atMost(givenName, MAX_PERSON_NAME_PART, "givenName");
            atMost(familyName, MAX_PERSON_NAME_PART, "familyName");
            atMost(description, MAX_DESCRIPTION, "description");
            if (kind == null) {
                throw new IllegalArgumentException("kind must be PERSON or ORGANIZATION");
            }
            PartyIdentifier id = PartyIdentifier.random();
            return switch (kind) {
                case "PERSON" -> new Person(id, PersonName.of(givenName, required(familyName, "familyName")),
                        List.of(), IsoGender.NOT_KNOWN, null, description, List.of(), List.of());
                case "ORGANIZATION" -> new Organization(id, OrganizationName.of(required(name, "name")), List.of(),
                        description, List.of(), List.of());
                default -> throw new IllegalArgumentException("kind must be PERSON or ORGANIZATION: " + kind);
            };
        }

        private static void atMost(String value, int max, String field) {
            if (value != null && value.length() > max) {
                throw new IllegalArgumentException(field + " must be at most " + max + " characters");
            }
        }

        private static String required(String value, String field) {
            if (value == null) {
                throw new IllegalArgumentException(field + " is required");
            }
            return value;
        }
    }
}
