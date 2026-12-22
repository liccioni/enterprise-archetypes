package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.RegisteredIdentifier;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
class PartyControllerTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyManager parties;

    /** An organization with a unique name, a registered identifier and addresses the API must not show. */
    private Organization acme() {
        Organization acme = new Organization(PartyIdentifier.random(),
                OrganizationName.of("Acme " + UUID.randomUUID()), List.of(), "makes widgets",
                List.of(new RegisteredIdentifier("01234567", "company number", "Companies House",
                        ValidityPeriod.ALWAYS)),
                List.of(new AddressProperties(new GeographicAddress(List.of("1 Factory Lane"), "Sheffield", null,
                                "S1 2AB", IsoCountryCode.of("GB")), Set.of("head office")),
                        new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"))));
        parties.addParty(acme);
        return acme;
    }

    @Test
    void showsAPartyWithoutItsAddresses() throws Exception {
        Organization acme = acme();

        MvcTestResult result = mvc.get().uri("/api/parties/{id}", acme.id().identifier()).exchange();

        assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"id": "%s", "kind": "ORGANIZATION", "name": "%s", "description": "makes widgets",
                 "registeredIdentifiers": [{"identifier": "01234567", "type": "company number",
                                            "registrationAuthority": "Companies House"}]}
                """.formatted(acme.id().identifier(), acme.name()));
        assertThat(result.getResponse().getContentAsString()).doesNotContain("Factory", "acme.example");
    }

    @Test
    void anUnknownPartyIsNotFound() {
        assertThat(mvc.get().uri("/api/parties/{id}", "no-such-party")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aMalformedIdentifierIsABadRequest() {
        assertThat(mvc.get().uri("/api/parties/{id}", "not an id!")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().contains("letters, digits and hyphens");
    }

    @Test
    void findsPartiesByName() {
        Organization acme = acme();

        assertThat(mvc.get().uri("/api/parties").param("name", acme.name().toUpperCase())).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").isEqualTo(List.of(acme.id().identifier()));
    }

    @Test
    void searchingNeedsAName() {
        assertThat(mvc.get().uri("/api/parties")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/parties").param("name", " ")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addsAnOrganization() throws Exception {
        MvcTestResult result = mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"kind": "ORGANIZATION", "name": "Widget Wholesale", "description": "buys in bulk"}
                        """).exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED).bodyJson()
                .extractingPath("$.name").isEqualTo("Widget Wholesale");
        String id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader("Location")).endsWith("/api/parties/" + id);
        assertThat(parties.findPartyByPartyIdentifier(new PartyIdentifier(id))).hasValueSatisfying(party -> {
            assertThat(party).isInstanceOf(Organization.class);
            assertThat(party.description()).isEqualTo("buys in bulk");
        });
    }

    @Test
    void addsAPerson() {
        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"kind": "PERSON", "givenName": "Carol", "familyName": "Smith"}
                        """)).hasStatus(HttpStatus.CREATED).bodyJson()
                .isLenientlyEqualTo("""
                        {"kind": "PERSON", "name": "Carol Smith", "registeredIdentifiers": []}
                        """);
    }

    /** Strings longer than V1's columns would fail in the database (a 500); they are refused up front instead. */
    @Test
    void oversizedFieldsAreBadRequests() {
        String name501 = "n".repeat(501);
        String name201 = "n".repeat(201);
        String description2001 = "d".repeat(2001);
        for (String body : List.of(
                "{\"kind\": \"ORGANIZATION\", \"name\": \"%s\"}".formatted(name501),
                "{\"kind\": \"PERSON\", \"familyName\": \"%s\"}".formatted(name201),
                "{\"kind\": \"PERSON\", \"givenName\": \"%s\", \"familyName\": \"Smith\"}".formatted(name201),
                "{\"kind\": \"ORGANIZATION\", \"name\": \"Acme\", \"description\": \"%s\"}"
                        .formatted(description2001))) {
            assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content(body))
                    .as(body.substring(0, 40)).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.detail").asString().contains("at most");
        }
        // At the limits, they fit.
        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content(
                "{\"kind\": \"ORGANIZATION\", \"name\": \"%s\", \"description\": \"%s\"}"
                        .formatted("n".repeat(500), "d".repeat(2000)))).hasStatus(HttpStatus.CREATED);
        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content(
                "{\"kind\": \"PERSON\", \"givenName\": \"%s\", \"familyName\": \"%s\"}"
                        .formatted("g".repeat(200), "f".repeat(200)))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void badPartiesAreBadRequests() {
        for (String body : List.of(
                "{\"kind\": \"ORGANIZATION\"}",
                "{\"kind\": \"ORGANIZATION\", \"name\": \"  \"}",
                "{\"kind\": \"PERSON\", \"givenName\": \"Carol\"}",
                "{\"kind\": \"ROBOT\", \"name\": \"R2\"}",
                "{\"name\": \"no kind\"}",
                "{\"kind\": \"PERSON\", \"familyName\": \"Smith\", \"description\": \" \"}",
                "not json",
                "")) {
            assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content(body))
                    .as(body).hasStatus(HttpStatus.BAD_REQUEST);
        }
    }
}
