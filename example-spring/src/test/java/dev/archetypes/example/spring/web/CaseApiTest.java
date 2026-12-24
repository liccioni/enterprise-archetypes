package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.archetypes.crm.CrmRoleTypes;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Customer service cases over HTTP (Phase 15, §6.6–6.7). */
@SpringBootTest
@AutoConfigureMockMvc
class CaseApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyRelationshipManager roles;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String bob = "bob-" + suffix;
    private final String alice = "alice-" + suffix;
    private final String carol = "carol-" + suffix;
    private final String bobName = "Bob Jones-" + suffix;
    private String bobRole;
    private String aliceRole;
    private String carolRole;

    private MvcTestResult post(String path, String json, Object... vars) {
        return mvc.post().uri(path, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private static String json(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    @BeforeEach
    void customerAndRepresentatives() throws Exception {
        for (PartyRoleType type : List.of(CrmRoleTypes.CUSTOMER, CrmRoleTypes.CUSTOMER_AGENT,
                CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE)) {
            if (roles.findRoleType(type.name()).isEmpty()) {
                roles.defineRoleType(type);
            }
        }
        person(bob, "Bob", "Jones-" + suffix, """
                {"kind": "TELECOM", "countryCode": "44", "areaCode": "0113", "number": "4960000", "uses": ["home"]},
                {"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "country": "GB", "uses": ["home"]}""");
        person(alice, "Alice", "Smith-" + suffix, """
                {"kind": "EMAIL", "emailAddress": "alice@acme.example", "uses": ["work"]},
                {"kind": "TELECOM", "countryCode": "44", "areaCode": "0161", "number": "4960555", "uses": ["work"]},
                {"kind": "GEOGRAPHIC", "lines": ["1 Factory Lane"], "city": "Leeds", "country": "GB", "uses": ["work"]}""");
        person(carol, "Carol", "White-" + suffix, """
                {"kind": "TELECOM", "countryCode": "44", "areaCode": "0161", "number": "4960999", "uses": ["work"]}""");
        bobRole = role(bob, CrmRoleTypes.CUSTOMER_NAME);
        aliceRole = role(alice, CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE_NAME);
        carolRole = role(carol, CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE_NAME);
    }

    private void person(String id, String givenName, String familyName, String addresses) {
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "PERSON", "givenName": "%s", "familyName": "%s", "addresses": [%s]}
                """.formatted(id, givenName, familyName, addresses))).hasStatus(HttpStatus.CREATED);
    }

    private String role(String party, String type) throws Exception {
        MvcTestResult result = post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(type), party);
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(json(result), "$.id");
    }

    private static String communication(String supplier, String client, String channel, String content) {
        return """
                {"supplier": "%s", "client": "%s", "channel": "%s", "content": "%s"}
                """.formatted(supplier, client, channel, content);
    }

    private MvcTestResult open(String title, String raisedBy, String first) {
        return post("/api/cases", """
                {"title": "%s", "briefDescription": "Bob's widgets", "raisedBy": "%s", "caseManager": "%s",
                 "priority": "high", "topicName": "delivery", "topicDescription": "When they arrived", "first": %s}
                """.formatted(title, raisedBy, aliceRole, first));
    }

    /** Opens a case Bob raised by phone to Alice; its identifier. */
    private String openCase(String title) throws Exception {
        MvcTestResult result = open(title, bobRole, communication(bobRole, aliceRole, "PHONE", "My widgets came late."));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(json(result), "$.id");
    }

    private String firstCommunication(String caseId) throws Exception {
        return JsonPath.read(json(mvc.get().uri("/api/cases/{id}", caseId).exchange()),
                "$.threads[0].communications[0].id");
    }

    @Test
    void opensACase() throws Exception {
        MvcTestResult result = open("Late widgets", bobRole,
                communication(bobRole, aliceRole, "PHONE", "My widgets came late."));
        String id = JsonPath.read(json(result), "$.id");
        assertThat(result).hasStatus(HttpStatus.CREATED).hasHeader("Location", "http://localhost/api/cases/" + id)
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.title").isEqualTo("Late widgets");
                    assertThat(json).extractingPath("$.briefDescription").isEqualTo("Bob's widgets");
                    assertThat(json).extractingPath("$.priority").isEqualTo("high");
                    assertThat(json).extractingPath("$.open").isEqualTo(true);
                    assertThat(json).extractingPath("$.start").isNotNull();
                    assertThat(json).extractingPath("$.end").isNull();
                    assertThat(json).extractingPath("$.raisedBy.id").isEqualTo(bobRole);
                    assertThat(json).extractingPath("$.raisedBy.type").isEqualTo("Customer");
                    assertThat(json).extractingPath("$.raisedBy.partyId").isEqualTo(bob);
                    assertThat(json).extractingPath("$.raisedBy.partyName").isEqualTo(bobName);
                    assertThat(json).extractingPath("$.caseManager.id").isEqualTo(aliceRole);
                    assertThat(json).extractingPath("$.threads[0].topicName").isEqualTo("delivery");
                    assertThat(json).extractingPath("$.threads[0].briefDescription").isEqualTo("When they arrived");
                    assertThat(json).extractingPath("$.threads[0].open").isEqualTo(true);
                    assertThat(json).extractingPath("$.threads[0].terminator").isNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].content")
                            .isEqualTo("My widgets came late.");
                    assertThat(json).extractingPath("$.threads[0].communications[0].supplier.partyId").isEqualTo(bob);
                    assertThat(json).extractingPath("$.threads[0].communications[0].client.partyId").isEqualTo(alice);
                    assertThat(json).extractingPath("$.threads[0].communications[0].participants").asArray().isEmpty();
                    assertThat(json).extractingPath("$.threads[0].communications[0].from")
                            .isEqualTo("+44 0113 4960000");
                    assertThat(json).extractingPath("$.threads[0].communications[0].to").isEqualTo("+44 0161 4960555");
                    assertThat(json).extractingPath("$.threads[0].communications[0].initiatedByCustomerSide")
                            .isEqualTo(true);
                    assertThat(json).extractingPath("$.threads[0].communications[0].dateReceived").isNotNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].dateSent").isNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].previous").isNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].routing").isNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].actions").asArray().isEmpty();
                });
        assertThat(mvc.get().uri("/api/cases/{id}", id)).hasStatusOk().bodyJson()
                .extractingPath("$.threads[0].communications[0].content").isEqualTo("My widgets came late.");
    }

    @Test
    void listsCasesNewestFirst() throws Exception {
        String earlier = openCase("Earlier " + suffix);
        String later = openCase("Later " + suffix);
        String list = json(mvc.get().uri("/api/cases").exchange());
        List<String> ids = JsonPath.read(list, "$[*].id");
        assertThat(ids.indexOf(later)).isNotNegative().isLessThan(ids.indexOf(earlier));
        assertThat(mvc.get().uri("/api/cases")).hasStatusOk().bodyJson().satisfies(json -> {
            int at = ids.indexOf(later);
            assertThat(json).extractingPath("$[%d].title".formatted(at)).isEqualTo("Later " + suffix);
            assertThat(json).extractingPath("$[%d].priority".formatted(at)).isEqualTo("high");
            assertThat(json).extractingPath("$[%d].raisedBy.partyName".formatted(at)).isEqualTo(bobName);
            assertThat(json).extractingPath("$[%d].caseManager.id".formatted(at)).isEqualTo(aliceRole);
            assertThat(json).extractingPath("$[%d].open".formatted(at)).isEqualTo(true);
            assertThat(json).extractingPath("$[%d].start".formatted(at)).isNotNull();
            assertThat(json).extractingPath("$[%d].threads".formatted(at)).isEqualTo(1);
        });
    }

    @Test
    void listsCasesRaisedByARole() throws Exception {
        String earlier = openCase("Earlier " + suffix);
        String later = openCase("Later " + suffix);
        String dave = "dave-" + suffix;
        person(dave, "Dave", "Brown-" + suffix, """
                {"kind": "TELECOM", "countryCode": "44", "areaCode": "0113", "number": "4960111", "uses": ["home"]}""");
        String daveRole = role(dave, CrmRoleTypes.CUSTOMER_NAME);
        MvcTestResult daves = open("Dave's " + suffix, daveRole,
                communication(daveRole, aliceRole, "PHONE", "Where is my order?"));
        String davesCase = JsonPath.read(json(daves), "$.id");

        assertThat(mvc.get().uri("/api/cases?raisedBy={role}", daveRole)).hasStatusOk().bodyJson()
                .extractingPath("$[*].id").asArray().containsExactly(davesCase);
        assertThat(mvc.get().uri("/api/cases?raisedBy={role}", bobRole)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[*].id").asArray().containsExactly(later, earlier);
        });
    }

    @Test
    void aRepresentativeCannotRaiseACase() {
        assertThat(open("Wrong way round", carolRole, communication(aliceRole, carolRole, "PHONE", "Hello")))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString()
                .contains("raised by a Customer");
    }

    @Test
    void aTopicWithASlashIsABadRequest() throws Exception {
        for (String topic : new String[] {"a/b", "a;b", "a\\\\b"}) {
            String first = communication(bobRole, aliceRole, "PHONE", "Hello");
            assertThat(post("/api/cases", """
                    {"title": "Odd topic", "briefDescription": "x", "raisedBy": "%s", "caseManager": "%s",
                     "priority": "high", "topicName": "%s", "topicDescription": "x", "first": %s}
                    """.formatted(bobRole, aliceRole, topic, first)))
                    .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                    .contains("topic");
            assertThat(post("/api/cases/{id}/threads", """
                    {"topicName": "%s", "briefDescription": "x", "first": %s}
                    """.formatted(topic, first), openCase("Thread topic " + topic)))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void aMissingAddressIsABadRequest() {
        assertThat(open("By email", bobRole, communication(bobRole, aliceRole, "EMAIL", "Hello")))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo(bobName + " has no email address");
        assertThat(open("By fax", bobRole, communication(bobRole, aliceRole, "FAX", "Hello")))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("channel must be one of EMAIL, PHONE, POSTAL: FAX");
    }

    @Test
    void repliesFollowOn() throws Exception {
        String caseId = openCase("Late widgets");
        String complaint = firstCommunication(caseId);
        assertThat(post("/api/cases/{id}/threads/{topic}/communications", """
                {"supplier": "%s", "client": "%s", "participants": ["%s"], "channel": "PHONE",
                 "content": "Sorry, I'll check.", "outcome": "checking", "previous": "%s"}
                """.formatted(aliceRole, bobRole, carolRole, complaint), caseId, "delivery"))
                .hasStatusOk().bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.threads[0].communications.length()").isEqualTo(2);
                    assertThat(json).extractingPath("$.threads[0].communications[1].previous").isEqualTo(complaint);
                    assertThat(json).extractingPath("$.threads[0].communications[1].outcome").isEqualTo("checking");
                    assertThat(json).extractingPath("$.threads[0].communications[1].participants[0].id")
                            .isEqualTo(carolRole);
                    assertThat(json).extractingPath("$.threads[0].communications[1].initiatedByCustomerSide")
                            .isEqualTo(false);
                    assertThat(json).extractingPath("$.threads[0].communications[1].dateSent").isNotNull();
                    assertThat(json).extractingPath("$.threads[0].communications[1].dateReceived").isNull();
                });
    }

    @Test
    void routesBetweenRepresentatives() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/threads/{topic}/communications", """
                {"supplier": "%s", "client": "%s", "channel": "PHONE", "content": "Can you take this?",
                 "routing": {"reason": "needs a manager", "isEscalation": true}}
                """.formatted(aliceRole, carolRole), caseId, "delivery")).hasStatusOk().bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.threads[0].communications[1].routing.reason")
                            .isEqualTo("needs a manager");
                    assertThat(json).extractingPath("$..routing.isEscalation").asArray().containsExactly(true);
                    assertThat(json).extractingPath("$.threads[0].communications[1].routing").asMap()
                            .containsOnlyKeys("reason", "isEscalation");
                });
    }

    @Test
    void aRoutingMustBeBetweenRepresentatives() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/threads/{topic}/communications", """
                {"supplier": "%s", "client": "%s", "channel": "PHONE", "content": "Pass me on",
                 "routing": {"reason": "wrong person", "isEscalation": false}}
                """.formatted(bobRole, aliceRole), caseId, "delivery")).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void addsAnActionAndRecordsAnOutcome() throws Exception {
        String caseId = openCase("Late widgets");
        String complaint = firstCommunication(caseId);
        assertThat(post("/api/cases/{id}/communications/{comm}/actions", """
                {"description": "Check the despatch date", "reason": "late delivery", "initiator": "%s"}
                """.formatted(alice), caseId, complaint)).hasStatusOk().bodyJson().satisfies(json -> {
                    String action = "$.threads[0].communications[0].actions[0]";
                    assertThat(json).extractingPath(action + ".description").isEqualTo("Check the despatch date");
                    assertThat(json).extractingPath(action + ".reason").isEqualTo("late delivery");
                    assertThat(json).extractingPath(action + ".status").isEqualTo("PENDING");
                    assertThat(json).extractingPath(action + ".start").isNotNull();
                    assertThat(json).extractingPath(action + ".end").isNull();
                    assertThat(json).extractingPath(action + ".initiator.partyId").isEqualTo(alice);
                    assertThat(json).extractingPath(action + ".initiator.partyName")
                            .isEqualTo("Alice Smith-" + suffix);
                    assertThat(json).extractingPath(action + ".initiator.when").isNotNull();
                    assertThat(json).extractingPath(action + ".initiator.reason").isEqualTo("late delivery");
                    assertThat(json).extractingPath(action + ".approvers").asArray().isEmpty();
                    assertThat(json).extractingPath(action + ".possibleOutcomes").asArray().isEmpty();
                    assertThat(json).extractingPath(action + ".actualOutcomes[0].description").isEqualTo("Pending");
                });
        assertThat(post("/api/cases/{id}/communications/{comm}/actions/{index}/outcomes", """
                {"description": "Despatched a week late", "reason": "warehouse backlog"}
                """, caseId, complaint, 0)).hasStatusOk().bodyJson().satisfies(json -> {
                    String outcomes = "$.threads[0].communications[0].actions[0].actualOutcomes";
                    assertThat(json).extractingPath(outcomes + "[*].description").asArray()
                            .containsExactly("Pending", "Despatched a week late");
                    assertThat(json).extractingPath(outcomes + "[1].reason").isEqualTo("warehouse backlog");
                });
    }

    @Test
    void anActionNeedsNoReasonOrInitiator() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/communications/{comm}/actions", """
                {"description": "Ring back"}
                """, caseId, firstCommunication(caseId))).hasStatusOk().bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.threads[0].communications[0].actions[0].reason").isNull();
                    assertThat(json).extractingPath("$.threads[0].communications[0].actions[0].initiator").isNull();
                });
    }

    @Test
    void anUnknownInitiatorIsNotFound() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/communications/{comm}/actions", """
                {"description": "Ring back", "initiator": "nobody-%s"}
                """.formatted(suffix), caseId, firstCommunication(caseId))).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aBadActionIndexIsABadRequest() throws Exception {
        String caseId = openCase("Late widgets");
        String complaint = firstCommunication(caseId);
        assertThat(post("/api/cases/{id}/communications/{comm}/actions", "{\"description\": \"Ring back\"}",
                caseId, complaint)).hasStatusOk();
        assertThat(post("/api/cases/{id}/communications/{comm}/actions/{index}/outcomes",
                "{\"description\": \"Done\"}", caseId, complaint, 5)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("no action at index 5");
    }

    @Test
    void startsASecondThread() throws Exception {
        String caseId = openCase("Late widgets");
        String thread = """
                {"topicName": "refund", "briefDescription": "Money back", "first": %s}
                """.formatted(communication(bobRole, aliceRole, "POSTAL", "Please refund me."));
        assertThat(post("/api/cases/{id}/threads", thread, caseId)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.threads.length()").isEqualTo(2);
            assertThat(json).extractingPath("$.threads[1].topicName").isEqualTo("refund");
            assertThat(json).extractingPath("$.threads[1].briefDescription").isEqualTo("Money back");
            assertThat(json).extractingPath("$.threads[1].communications[0].from").isEqualTo("2 Mill Road, GB");
            assertThat(json).extractingPath("$.threads[1].communications[0].to")
                    .isEqualTo("1 Factory Lane, Leeds, GB");
        });
        assertThat(post("/api/cases/{id}/threads", thread, caseId)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void endsAThread() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/threads/{topic}/end", "{\"terminator\": \"%s\"}".formatted(alice),
                caseId, "delivery")).hasStatusOk().bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.threads[0].open").isEqualTo(false);
                    assertThat(json).extractingPath("$.threads[0].end").isNotNull();
                    assertThat(json).extractingPath("$.threads[0].terminator.partyName")
                            .isEqualTo("Alice Smith-" + suffix);
                    assertThat(json).extractingPath("$.open").isEqualTo(true);
                });
    }

    @Test
    void endsAThreadWithNoBody() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(mvc.post().uri("/api/cases/{id}/threads/{topic}/end", caseId, "delivery")).hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.threads[0].open").isEqualTo(false);
                    assertThat(json).extractingPath("$.threads[0].terminator").isNull();
                });
        assertThat(post("/api/cases/{id}/threads/{topic}/end", "{}", caseId, "nope")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aClosedCaseTakesNoMoreMessages() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(mvc.post().uri("/api/cases/{id}/close", caseId)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.open").isEqualTo(false);
            assertThat(json).extractingPath("$.end").isNotNull();
            assertThat(json).extractingPath("$.threads[0].open").isEqualTo(false);
        });
        assertThat(post("/api/cases/{id}/threads/{topic}/communications",
                communication(aliceRole, bobRole, "PHONE", "Anything else?"), caseId, "delivery"))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.get().uri("/api/cases/{id}", caseId)).hasStatusOk().bodyJson()
                .extractingPath("$.threads[0].communications.length()").isEqualTo(1);
        assertThat(mvc.get().uri("/api/cases?raisedBy={role}", bobRole)).hasStatusOk().bodyJson()
                .extractingPath("$[0].open").isEqualTo(false);
    }

    @Test
    void anUnknownCaseIsNotFound() {
        assertThat(mvc.get().uri("/api/cases/nope")).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.post().uri("/api/cases/nope/close")).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void anUnknownCommunicationIsNotFound() throws Exception {
        String caseId = openCase("Late widgets");
        assertThat(post("/api/cases/{id}/communications/{comm}/actions", "{\"description\": \"Ring back\"}",
                caseId, "nope")).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
