# Phase 15: Customer service cases Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show the library's CRM cases (ch 6) through the Spring app: demo data, `/api/cases` endpoints for every manager operation, a "Customer service" section in the back office, and a Cucumber journey.

**Architecture:** The existing `JpaCustomerCommunicationManager` (Flyway V4) does all the work and enforces §6.6; a new `CaseController` maps requests onto it, picking addresses by channel and generating identifiers. A `CustomerServiceRunner` seeds roles and one case. The React app gets `src/cases/` screens using the Phase 14 client and patterns.

**Tech Stack:** Java 25, Spring Boot 4.2.1 (MockMvcTester, Jackson 3), Flyway/H2; React + TypeScript + Mantine + TanStack Query, Vitest + RTL + MSW; Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-24-crm-cases-design.md`

## Global Constraints

- One branch, `crm-cases`, merged once; every task leaves `./gradlew build` green.
- No library changes (`archetypes/` untouched). App-level finders go on the Jpa* classes, as Phase 14 did.
- Errors: `RuleViolationException` → 409 (global `ApiErrors`); `NoSuchElementException` → 404 and `IllegalArgumentException` → 400 for the case endpoints (scoped advice); every error is ProblemDetail JSON.
- Communication identifiers are server-generated UUIDs; times default to now (`Instant.now()`).
- `channel` is one of `EMAIL`, `PHONE`, `POSTAL`; the first address of that kind on each party is used; none → 400 naming the party and the channel.
- Front end: TS strict, no `dangerouslySetInnerHTML`, forms validate as you type (`validateInputOnBlur`/`validateInputOnChange`), server ProblemDetail shown via `ProblemAlert` at the form; table rows that are also links guard row clicks inside `<a>`; every API path literal lives in `example-web/src/api/*.ts`.
- JaCoCo floors in root `build.gradle.kts` still pass (Spring 0.99/0.98, e2e 0.46/0.29).
- Conventional Commits; commits on `crm-cases` only, never pushed without the user asking.
- Action closing: the manager has no operation to close an action and the library is not changed, so the outcome endpoint has **no** `close` flag; this is a known gap (spec "Left to the builder" ruling, made at plan time).

## Review Focus

1. A message on an ended thread or a closed case must be refused with 409 and the stored case left as it was — pinned in Task 2 (`aClosedCaseTakesNoMoreMessages`) and Task 5 (a 409 on a message leaves the page as it was).
2. Replying to a routing must address the case's raisedBy role, not swap representatives — pinned in Task 5 (`replyToARoutingGoesToTheCustomer`).
3. A party without an address for the chosen channel gives a 400 naming both, not a 500 — pinned in Task 2 (`aMissingAddressIsABadRequest`).
4. Unknown case, communication, topic or action index give 404 (or 400 for a bad index), never 500 — pinned in Task 2.
5. The seeded case must load on a fresh start and under the e2e per-scenario clean/migrate — pinned in Task 1 (runner test) and Task 6 (journey Background).

---

### Task 1: Demo data and the roles-by-type endpoint

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/CustomerServiceRunner.java`
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/partyrelationship/PartyRoleRepository.java`, `JpaPartyRelationshipManager.java` (add `rolesOfType`)
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/RoleSummaryView.java`; Modify: `RoleController.java` (or a new `RolesByTypeController`) for `GET /api/roles`
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/crm/JpaCustomerCommunicationManager.java` (add `allCases()`)
- Test: `CustomerServiceRunnerTest.java`, additions to `JpaCustomerCommunicationManagerTest`, the relationship manager's JPA test, `RolesApiTest`

**Interfaces:**
- Produces (Java): `public List<PartyRole> JpaPartyRelationshipManager.rolesOfType(String typeName)` (assignment order); `public List<CustomerServiceCase> JpaCustomerCommunicationManager.allCases()` (newest `start` first, then id).
- Produces (HTTP): `GET /api/roles?type=<name>` → `RoleSummaryView[]` = `record RoleSummaryView(String id, String type, String partyId, String partyName)`; unknown type → `[]`; missing `type` → 400.
- Produces (data): `CustomerServiceRunner` `@Order(3)`, `@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")`: defines `CrmRoleTypes.CUSTOMER`, `CUSTOMER_AGENT`, `CUSTOMER_SERVICE_REPRESENTATIVE` (skip any already defined); adds person **Carol White** with email `carol.white@acme.example` and phone `+44 0161 4960999`, both with use "work"; adds a work phone `+44 0161 4960555` to Alice Smith; roles: Bob → Customer, Alice → Customer service representative, Carol → Customer service representative; opens case title "Widgets arrived late", brief description "Bob's order of 12 widgets", raisedBy Bob's Customer role, caseManager Alice's representative role, priority "high", topic "delivery", topic description "When the widgets arrived"; first communication Bob → Alice, PHONE, content "My 12 widgets came a week late."; then Alice → Bob, PHONE, previous = the first, content "Sorry — I'll check when they were despatched."; then on Alice's message `Action.pending("Check the despatch date", now)`.

- [ ] **Step 1: Write the failing JPA tests** — `rolesOfTypeListsInAssignmentOrder`, `rolesOfAnUnknownTypeIsEmpty`; `allCasesAreNewestFirst` (two cases opened at different instants).
- [ ] **Step 2: Run them, see compile FAIL** — `./gradlew :example-spring:test --tests '*JpaPartyRelationshipManagerTest' --tests '*JpaCustomerCommunicationManagerTest'`.
- [ ] **Step 3: Implement** `rolesOfType` (repository `findByTypeNameOrderBySeq`) and `allCases`; run → PASS.
- [ ] **Step 4: Write the failing API test** in `RolesApiTest`: `rolesOfAType` (two Employee roles → ids, partyName), `rolesOfAnUnknownTypeAreNone`, `aTypeIsRequired` (400 problem+json). Run → FAIL (404/405).
- [ ] **Step 5: Implement `GET /api/roles`**; run → PASS.
- [ ] **Step 6: Write the failing runner test** `CustomerServiceRunnerTest` (`@SpringBootTest` with the widget-sale property on): exactly one case titled "Widgets arrived late", one thread "delivery" with two communications (the second's `previous` is the first) and one pending action; Carol White exists with an email and a phone; `rolesOfType("Customer service representative")` names Alice and Carol; Run → FAIL.
- [ ] **Step 7: Implement `CustomerServiceRunner`**; run → PASS; then `./gradlew :example-spring:test` (existing tests that count parties or roles under the widget-sale property may need updating — ledger each).
- [ ] **Step 8: Commit** — `feat: customer service demo data and roles by type`

---

### Task 2: Case API

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/CaseController.java`, `CaseApiErrors.java`, `CaseView.java` (case, thread, communication, action, outcome, role ref nested records), `CaseSummaryView.java`, `NewCase.java`, `NewThread.java`, `NewCommunication.java`, `NewAction.java`, `NewOutcome.java`, `NewThreadEnd.java`, `Channels.java` (channel → address picking)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/CaseApiTest.java`, `ChannelsTest.java`

**Interfaces:**
- Consumes: `JpaCustomerCommunicationManager` (incl. `allCases()`), `PartyRelationshipManager` (`findRole`, `findPartyByPartyRoleIdentifier`), `PartyManager`.
- Produces (HTTP; JSON field names exactly as here):
  - `GET /api/cases[?raisedBy=<roleId>]` → `CaseSummaryView[]` = `{id, title, priority, raisedBy: RoleRef, caseManager: RoleRef, open: boolean, start, threads: int}`, newest first; `RoleRef = {id, type, partyId, partyName}`.
  - `GET /api/cases/{id}` → `CaseView` = `{id, title, briefDescription, priority, raisedBy, caseManager, open, start, end, threads: [ThreadView]}`; `ThreadView = {topicName, briefDescription, open, start, end, terminator: SignatureView|null, communications: [CommunicationView]}`; `CommunicationView = {id, supplier: RoleRef, client: RoleRef, participants: [RoleRef], from: string, to: string, dateSent, dateReceived, initiatedByCustomerSide, content, outcome, previous, routing: {reason, isEscalation}|null, actions: [ActionView]}`; `ActionView = {description, reason, status, start, end, initiator: SignatureView|null, approvers: [SignatureView], possibleOutcomes: [OutcomeView], actualOutcomes: [OutcomeView]}`; `OutcomeView = {description, reason}`; `SignatureView = {partyId, partyName, when, reason}`. `from`/`to` are address text as `AddressView` writes it.
  - `POST /api/cases` body `NewCase {title, briefDescription, raisedBy, caseManager, priority, topicName, topicDescription, first: NewCommunication}` → 201 + Location, `CaseView`.
  - `POST /api/cases/{id}/threads` body `NewThread {topicName, briefDescription, first: NewCommunication}` → `CaseView`.
  - `POST /api/cases/{id}/threads/{topic}/communications` body `NewCommunication {supplier, client, participants?, channel, content, outcome?, previous?, routing?: {reason, isEscalation}}` → `CaseView`.
  - `POST /api/cases/{id}/communications/{commId}/actions` body `NewAction {description, reason?, initiator?: partyId}` → `CaseView` (action from `Action.pending`, with reason and initiator signature at now when given).
  - `POST /api/cases/{id}/communications/{commId}/actions/{index}/outcomes` body `NewOutcome {description, reason?}` → `CaseView`.
  - `POST /api/cases/{id}/threads/{topic}/end` body `NewThreadEnd {terminator?: partyId}` (body optional) → `CaseView`.
  - `POST /api/cases/{id}/close` → `CaseView`.
- Produces (Java): `static Address Channels.addressOf(Party party, String channel)` — first `TelecomAddress` for PHONE, `EmailAddress` for EMAIL, `GeographicAddress` for POSTAL; unknown channel or none found → IAE `"<party name> has no <phone|email|postal> address"` / `"channel must be one of EMAIL, PHONE, POSTAL: <x>"`.
- `CaseApiErrors`: `@RestControllerAdvice(assignableTypes = CaseController.class)`, highest precedence, `NoSuchElementException` → 404.

- [ ] **Step 1: Write the failing `ChannelsTest`**: phone/email/postal pick the first of that kind; missing → IAE message naming party and channel; unknown channel → IAE.
- [ ] **Step 2: Run, see FAIL; implement `Channels`; run → PASS.**
- [ ] **Step 3: Write the failing `CaseApiTest`** (MockMvcTester; set up roles and parties per test with unique names, as `ListApiTest` does):

```java
@Test void opensACase()                       // POST → 201, Location, threads[0].communications[0].content, dateReceived set (customer side), dateSent null
@Test void listsCasesNewestFirst()            // two cases → $[0] is the later; raisedBy.partyName
@Test void listsCasesRaisedByARole()          // ?raisedBy= filters
@Test void aRepresentativeCannotRaiseACase()  // raisedBy = a rep role → 409 detail mentions "raised by a Customer"
@Test void aMissingAddressIsABadRequest()     // channel EMAIL, Bob has none → 400 detail "Bob ... has no email address"
@Test void repliesFollowOn()                  // add communication with previous → previous id in view
@Test void routesBetweenRepresentatives()     // routing {reason, isEscalation:true} rep→rep → routing in view
@Test void aRoutingMustBeBetweenRepresentatives() // routing customer→rep → 409
@Test void addsAnActionAndRecordsAnOutcome()  // action pending; outcome appended to actualOutcomes
@Test void aBadActionIndexIsABadRequest()     // index 5 → 400
@Test void startsASecondThread()              // POST threads → 2 threads; duplicate topic → 400
@Test void endsAThread()                      // end with terminator → open false, terminator.partyName
@Test void aClosedCaseTakesNoMoreMessages()   // close, then add communication → 409; GET shows unchanged count
@Test void anUnknownCaseIsNotFound()          // GET /api/cases/nope → 404 problem+json; POST to it → 404
@Test void anUnknownCommunicationIsNotFound() // actions on unknown commId → 404
```

- [ ] **Step 4: Run, see FAIL** — `./gradlew :example-spring:test --tests '*CaseApiTest'` (404s: no controller).
- [ ] **Step 5: Implement** the controller, request records (each with a `to…` method building library objects) and views; IAE vs 404 vs 409 as the constraints say; check that the library's own exceptions for an unknown topic/communication are `NoSuchElementException` (→ 404) and ledger any that aren't.
- [ ] **Step 6: Run → PASS, then `./gradlew :example-spring:test`** (coverage floors: add tests for any uncovered branch, e.g. null optional fields).
- [ ] **Step 7: Commit** — `feat: customer service case API`

---

### Task 3: Client for cases and roles

**Files:**
- Create: `example-web/src/api/cases.ts`; Modify: `example-web/src/api/types.ts`, `example-web/src/api/roles.ts` (add `rolesOfType`)
- Test: `example-web/src/api/cases.test.ts`

**Interfaces:**
- Produces types mirroring Task 2 exactly: `RoleRef`, `CaseSummary`, `CaseView`, `ThreadView`, `CommunicationView`, `ActionView`, `OutcomeView`, `SignatureView`, `Channel = "EMAIL" | "PHONE" | "POSTAL"`, `NewCase`, `NewThread`, `NewCommunication`, `NewAction`, `NewOutcome`, `NewThreadEnd`; `RoleSummary {id, type, partyId, partyName}`.
- Produces functions: `listCases(raisedBy?)`, `getCase(id)`, `openCase(req)`, `startThread(caseId, req)`, `addCommunication(caseId, topic, req)`, `addAction(caseId, commId, req)`, `recordOutcome(caseId, commId, index, req)`, `endThread(caseId, topic, req?)`, `closeCase(caseId)`, `rolesOfType(type)`; topic names are URL-encoded with the client's `enc`.

- [ ] **Step 1: Write failing tests** (MSW): `listCases("r1")` requests `/api/cases?raisedBy=r1`; `addCommunication("c1","late delivery",…)` posts to `/api/cases/c1/threads/late%20delivery/communications` with the body; `endThread` without a body posts `{}`; a 409 becomes `ApiError` with its detail; `rolesOfType("Customer service representative")` encodes the query.
- [ ] **Step 2: Run → FAIL; implement; run → PASS** (`npm test && npm run lint` in example-web/).
- [ ] **Step 3: Commit** — `feat: typed client for customer service cases`

---

### Task 4: Cases table and New case

**Files:**
- Create: `example-web/src/cases/CasesPage.tsx`, `NewCaseForm.tsx`, `RolePicker.tsx`, `MessageFields.tsx` (from/to/channel/content inputs reused by Task 5)
- Modify: `example-web/src/App.tsx` (routes `/cases`, `/cases/:id`), `example-web/src/layout/Shell.tsx` (sidebar "Customer service")
- Test: `src/cases/CasesPage.test.tsx`, `NewCaseForm.test.tsx`, update `src/layout/Shell.test.tsx` / `src/App.test.tsx` as needed

**Interfaces:**
- Consumes: Task 3 functions.
- Produces: `<RolePicker types={string[]} label value onChange />` (Mantine `Select` of `partyName — type` from `rolesOfType` for each type, one query per type); `<MessageFields form prefix />` (supplier, client, channel `SegmentedControl` EMAIL/PHONE/POSTAL default PHONE, content textarea; validation: all required, supplier ≠ client).

- [ ] **Step 1: Write failing tests**: table shows title (link to `/cases/:id`), raised by, managed by, priority, Open/Closed badge, opened date (`when`), threads; filter Open/Closed/All (default Open); empty state "No cases yet" and "No cases match"; sidebar has "Customer service" and highlights on `/cases/x`. `NewCaseForm`: raised-by picker lists Customer and Customer agent roles, case manager lists representatives; first message supplier defaults to raised by and client to case manager; required-field messages as you type; submit posts the `NewCase` shape and navigates to the new case; a 409 shows its detail.
- [ ] **Step 2: Run → FAIL; implement; run → PASS** (`npm test && npm run lint`).
- [ ] **Step 3: Commit** — `feat: customer service cases table and new case form`

---

### Task 5: Case page

**Files:**
- Create: `example-web/src/cases/CasePage.tsx`, `ThreadCard.tsx`, `CommunicationNode.tsx`, `replyTree.ts`, `ReplyForm.tsx`, `RouteForm.tsx`, `ActionForm.tsx`, `OutcomeForm.tsx`, `NewThreadForm.tsx`
- Modify: `example-web/src/parties/PartyPage.tsx` (a "Cases" card)
- Test: `src/cases/replyTree.test.ts`, `CasePage.test.tsx`, update `src/parties/PartyPage.test.tsx`

**Interfaces:**
- Consumes: Task 3 functions, Task 4 `RolePicker` and `MessageFields`.
- Produces: `replyTree(communications: CommunicationView[]): ReplyNode[]` where `type ReplyNode = {communication: CommunicationView; replies: ReplyNode[]}` — roots are those with `previous` null or not in the thread, children in list order; `replyDefaults(c: CommunicationView, kase: CaseView): {supplier: string; client: string; previous: string}` — swap supplier/client, except a routing: supplier = the routing's client, client = `kase.raisedBy.id`.
- Every mutation sets the query data from the returned `CaseView` and invalidates `["cases"]`.

- [ ] **Step 1: Write failing pure tests** (`replyTree.test.ts`): a flat list with previous links nests correctly; a communication whose previous is in another thread is a root; order kept; `replyDefaults` swaps for a normal message; `replyToARoutingGoesToTheCustomer` (routing Alice→Carol → supplier Carol, client = raisedBy).
- [ ] **Step 2: Run → FAIL; implement `replyTree.ts`; run → PASS.**
- [ ] **Step 3: Write failing screen tests** (`CasePage.test.tsx`, MSW with a case fixture of two threads, a routing with `isEscalation`, an action with two outcomes): header shows title, Open badge, priority, raised by/managed by, opened date; each thread card shows topic and its tree (a reply is nested inside its parent node); a routing shows an "Escalated" badge and its reason; an action shows status and outcomes; **Reply** opens a form prefilled per `replyDefaults` and posts `previous`; **Route** posts `routing` with the escalation toggle; **Add action** and **Record outcome** post their bodies; **End thread** and **Close case** post and hide their buttons once closed/ended; a 409 shows its detail and leaves the page as it was; unknown id shows "No case <id>". Party page: a "Cases" card lists cases from `listCases(roleId)` for each customer-side role of the party.
- [ ] **Step 4: Run → FAIL; implement; run → PASS** (`npm test && npm run lint`), then `./gradlew build`.
- [ ] **Step 5: Commit** — `feat: customer service case page`

---

### Task 6: Journey, docs and checks

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/customer-service.feature`
- Modify: `ROADMAP.md` (Phase 15 section; Status; Next), `README.md` if it lists sections
- Modify: `example-spring/src/test/java/.../web/DemoPageTest.java` only if its expected path set needs the new client paths (it should, since the set is exact)

**Interfaces:**
- Consumes: Task 1 seed data and Task 2 endpoints; existing e2e steps (`When I GET/POST`, `the response JSON has:`, placeholders `<name>`); add a step only if one is missing, and ledger it.

- [ ] **Step 1: Write the journey** (Background: the widget sale has been recorded; look up role ids via `GET /api/roles?type=…` into placeholders): the seeded case is listed; Bob raises a new case to Alice; Alice replies; Alice routes it to Carol as an escalation ("needs a refund decision"); Carol adds an action "Refund the delivery charge" and records the outcome "Refunded"; the thread ends with Carol as terminator; the case closes; a further message is refused with 409; the case still has the same number of communications.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` → PASS; raise the e2e JaCoCo floor only if measured coverage rose (never lower it).
- [ ] **Step 3: Update `DemoPageTest`'s expected path set** for `/api/cases`, `/api/cases/`, `/api/roles` (exact set from the client) → `./gradlew :example-spring:test --tests '*DemoPageTest'` PASS.
- [ ] **Step 4: Docs** — ROADMAP: "Phase 15: Customer service cases (2026-12-24)" section after Phase 14 in the same style (endpoints, screens, demo data, the action-closing gap, #60 split out); Status line (Phase 14 merged in PR #57 and released as v0.5.0; Phase 15 built on `crm-cases`); Next starts at Phase 16.
- [ ] **Step 5: Run `./gradlew build`** → BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** — `feat: customer service journey and docs`
- [ ] **Step 7: Manual browser check** (controller, after the final review): open the seeded case, reply, route as an escalation, add an action and an outcome, end the thread, close the case, see a 409 on a refused message, check the party page's Cases card, light and dark, a phone-width window, no console errors.

---

## GitHub tracking (done at plan time)

Milestone "Phase 15: CRM showcase" (existing, #4) gets one issue per task above; #23 is closed by the merge PR.
