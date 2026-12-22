package dev.archetypes.e2e;

import io.cucumber.java.en.Given;

/** Parties a scenario starts from, added through the API as any client would. */
public class PartySteps {

    private final ApiSteps api;

    public PartySteps(ApiSteps api) {
        this.api = api;
    }

    private void add(String json) throws Exception {
        api.post("/api/parties", json);
        api.status(201);
    }

    /** A person with the identifier {@code alice}-style lower-cased given name. */
    @Given("a person {string} known also as {string} and preferred as {string}")
    public void person(String name, String otherName, String preferred) throws Exception {
        String[] legal = name.split(" ", 2);
        String[] other = otherName.split(" ", 2);
        add("""
                {"id": "%s", "kind": "PERSON", "givenName": "%s", "familyName": "%s", "preferredName": "%s",
                 "otherNames": [{"givenName": "%s", "familyName": "%s"}]}
                """.formatted(legal[0].toLowerCase(java.util.Locale.ROOT), legal[0], legal[1], preferred, other[0],
                other[1]));
    }

    @Given("an organization {string} registered as {string} by {string}")
    public void organization(String name, String identifier, String authority) throws Exception {
        add("""
                {"kind": "ORGANIZATION", "name": "%s",
                 "registeredIdentifiers": [{"identifier": "%s", "registrationAuthority": "%s"}]}
                """.formatted(name, identifier, authority));
    }
}
