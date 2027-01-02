package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.party.PartyIdentifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * The shared API errors mapping covers the shop's own controllers too: what a client gets wrong in an order request,
 * or in the party-orders lookup the shop serves, is a problem-details 400, not a 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShopApiErrorsTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void anOrderForAnUnknownPartyIsABadRequest() {
        assertThat(mvc.post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"kind": "SALES", "salesChannel": "web", "parties": {"PURCHASER": "nobody"}, "lines": []}
                """)).hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("no party nobody");
    }

    @Test
    void aPartysOrdersAreListedByRole() {
        assertThat(mvc.get().uri("/api/parties/{id}/orders", PartyIdentifier.random().identifier())
                .param("role", "PURCHASER")).hasStatusOk().bodyJson().extractingPath("$").asArray().isEmpty();
    }

    @Test
    void aMalformedPartyIdInThePartyOrdersLookupIsAProblem() {
        assertThat(mvc.get().uri("/api/parties/{id}/orders", "not an id!").param("role", "PURCHASER"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").asString().contains("letters, digits and hyphens");
    }
}
