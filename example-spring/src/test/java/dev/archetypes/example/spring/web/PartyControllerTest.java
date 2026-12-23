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
    void showsAPartyWithItsAddresses() throws Exception {
        Organization acme = acme();

        MvcTestResult result = mvc.get().uri("/api/parties/{id}", acme.id().identifier()).exchange();

        assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"id": "%s", "kind": "ORGANIZATION", "name": "%s", "description": "makes widgets",
                 "registeredIdentifiers": [{"identifier": "01234567", "type": "company number",
                                            "registrationAuthority": "Companies House"}],
                 "addresses": [
                   {"kind": "GEOGRAPHIC", "text": "1 Factory Lane, Sheffield, S1 2AB, GB", "uses": ["head office"],
                    "validFrom": null, "validTo": null},
                   {"kind": "EMAIL", "text": "hello@acme.example", "uses": ["enquiries"],
                    "validFrom": null, "validTo": null}]}
                """.formatted(acme.id().identifier(), acme.name()));
    }

    @Test
    void addsAnAddressToAParty() {
        Organization acme = acme();

        assertThat(mvc.post().uri("/api/parties/{id}/addresses", acme.id().identifier())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"kind": "TELECOM", "countryCode": "44", "nationalDirectDialingPrefix": "0", "areaCode": "114",
                         "number": "4960000", "physicalType": "landline", "uses": ["switchboard", "enquiries"],
                         "validFrom": "2027-01-01T00:00:00Z"}
                        """)).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
                            assertThat(json).extractingPath("$.addresses.length()").isEqualTo(3);
                            assertThat(json).extractingPath("$.addresses[2].kind").isEqualTo("TELECOM");
                            assertThat(json).extractingPath("$.addresses[2].text").isEqualTo("+44 0 114 4960000");
                            assertThat(json).extractingPath("$.addresses[2].uses")
                                    .isEqualTo(List.of("enquiries", "switchboard"));
                            assertThat(json).extractingPath("$.addresses[2].validFrom")
                                    .isEqualTo("2027-01-01T00:00:00Z");
                        });
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().addresses()).hasSize(3);
    }

    @Test
    void addressRefusals() {
        Organization acme = acme();
        String email = """
                {"kind": "EMAIL", "emailAddress": "hello@acme.example", "uses": ["enquiries"]}
                """;

        assertThat(mvc.post().uri("/api/parties/{id}/addresses", acme.id().identifier())
                .contentType(MediaType.APPLICATION_JSON).content(email)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().contains("already has this address");
        assertThat(mvc.post().uri("/api/parties/{id}/addresses", "nobody")
                .contentType(MediaType.APPLICATION_JSON).content(email)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no party nobody");
        assertThat(mvc.post().uri("/api/parties/{id}/addresses", acme.id().identifier())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "city": "Manchester", "uses": ["home"]}
                        """)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("country is required");
        assertThat(parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().addresses()).hasSize(2);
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
    void searchingNeedsANameOrARegisteredIdentifier() {
        assertThat(mvc.get().uri("/api/parties")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/parties").param("name", " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/parties").param("name", "Acme").param("registeredIdentifier", "1"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("give exactly one of name or registeredIdentifier");
        assertThat(mvc.get().uri("/api/parties").param("registeredIdentifier", "1"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("registrationAuthority is required");
    }

    @Test
    void findsPartiesByRegisteredIdentifier() {
        Organization acme = acme();

        assertThat(mvc.get().uri("/api/parties").param("registeredIdentifier", "01234567")
                .param("registrationAuthority", "Companies House")).hasStatusOk()
                .bodyJson().extractingPath("$[*].id").asArray().contains(acme.id().identifier());
    }

    @Test
    void deletesAParty() {
        Organization acme = acme();
        String path = "/api/parties/" + acme.id().identifier();

        assertThat(mvc.delete().uri(path)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(parties.findPartyByPartyIdentifier(acme.id())).isEmpty();
        assertThat(mvc.delete().uri(path)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void reusingAnIdentifierIsAConflict() {
        Organization acme = acme();

        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content(
                "{\"id\": \"%s\", \"kind\": \"ORGANIZATION\", \"name\": \"Again\"}".formatted(acme.id().identifier())))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString().contains("§4.6");
    }

    @Test
    void aMissingValueIsABadRequest() {
        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content("""
                        {"kind": "PERSON", "familyName": "Smith", "addresses": [{"kind": "EMAIL", "uses": ["home"]}]}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("emailAddress is required");
    }

    /** A value only the database limits, such as a city longer than its column, is refused rather than a 500. */
    @Test
    void aValueTheDatabaseWontHoldIsABadRequest() {
        assertThat(mvc.post().uri("/api/parties").contentType(MediaType.APPLICATION_JSON).content("""
                        {"kind": "PERSON", "familyName": "Smith", "addresses": [{"kind": "GEOGRAPHIC",
                         "lines": ["1 Road"], "country": "GB", "uses": ["home"], "city": "%s"}]}
                        """.formatted("c".repeat(1000))))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                .contains("database constraint");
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
