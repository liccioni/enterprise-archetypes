# Phases 1–2: Build Setup and Parties Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Gradle build with a framework-free `archetypes` library holding the core of the Party (ch 4) and
PartyRelationship (ch 5) archetypes, plus a terminal story that registers Acme, hires Alice, and shows a book
rule rejecting a bad role.

**Architecture:** Immutable records and sealed interfaces; things with identity compare by identifier; archetypes
refer to each other by identifier. A type checks its own invariants on construction; rules that need other
objects (§5.7) are checked by the manager that records the object. Managers are interfaces with in-memory
implementations.

**Tech Stack:** Java 25, Gradle 9.x wrapper (Kotlin DSL), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Book source for this plan: chapters 4–5, read
from `~/.cache/enterprise-archetypes/book/html/ch04.html` and `ch05.html` (see spec §3, §7).

## Global Constraints

- Java 25 toolchain. Gradle wrapper 9.1 or later (local Gradle 8.8 cannot build Java 25).
- The `archetypes` module has **no runtime dependencies** beyond the JDK and **no framework annotations**.
- Test dependencies only: JUnit Jupiter, AssertJ, jqwik (latest stable versions).
- `groupId` `dev.archetypes`, base package `dev.archetypes`, library artifact `archetypes`, version `0.1.0-SNAPSHOT`.
- All types immutable. List/Set components are defensively copied (`List.copyOf`/`Set.copyOf`) and never null
  (absent = empty). Optional single values are nullable record components, documented as such.
- Things with identity (`Person`, `Organization`, `PartyRole`) override `equals`/`hashCode` to use the identifier only.
  Pure values keep record equality.
- Own-invariant failures: `NullPointerException` (via `Objects.requireNonNull(x, "<field>")`) for a missing
  mandatory value, `IllegalArgumentException` for a malformed one. Book-rule failures that involve other objects:
  `dev.archetypes.common.RuleViolationException`, whose message starts with the book section, e.g. `"§5.7 ..."`.
- Test display names cite the book section they come from (`@DisplayName("§4.6 ...")`). Never quote the book.
- Where the Java shape departs from the book's UML, a one-line comment says so and why.
- **Git:** work on branch `phase-1-2-parties`. **Never commit** unless the user asks in that moment (user's global
  rule). Each task ends at a checkpoint where the changes are left for review.

## Decisions this plan makes (Claude's calls on book ambiguities)

Recorded here so reviewers can check them against the book:

1. `ISOGender` is included in Person's core (the diagram makes it mandatory).
2. `Organization` is a concrete record; the book's abstract Organization with Company/CompanyGroup/OrganizationUnit
   subclasses is an extra, and tailoring is by data, not subclassing (spec §5.1).
3. Party's optional `PartyAuthentication` list is left out; `PartyAuthentication` exists only as an interface
   a host app implements, referenced optionally from `PartySignature`.
4. `PartyRole` always has a `PartyRoleType` and a `PartyRoleIdentifier` (book: both 0..1). Role name and description
   live on the type, as the book recommends when types are used (§5.6).
5. `PartyRoleConstraint` names a `PartyKind` (`PERSON`/`ORGANIZATION`), not a free string.
6. `PartyRelationshipConstraint` compares **role type names**, client and supplier sides kept distinct.
7. `PartyRelationship` has no identifier (the book gives it none); it is a value of (client role id, supplier role id,
   type), so the same pair can't hold the same relationship type twice. This is a library rule, not the book's, so
   it is refused with `IllegalArgumentException`, not `RuleViolationException`. *(Revised 2026-11-18 after review.)*
12. *(Added 2026-11-18 after review.)* A deleted party's identifier is retired and never reused, and the
    relationship manager refuses a second role or relationship type that reuses a name in use with a different
    definition, because constraints match types by name.
8. `findPartyByPartyRoleIdentifier` moves from PartyManager to the relationship manager's role lookup, so the
   party package doesn't depend on the relationship package.
9. Book `TimeDate` → `java.time.Instant` for validity and signatures; `LocalDate` for date of birth.
10. In GeographicAddress, `city`, `regionOrState`, `zipOrPostCode` are nullable; in TelecomAddress only `number` is
    mandatory (the book's prose implies the rest can be absent).
11. `Party.name()` for a Person is the preferred name if set, else given + family name; for an Organization it's the
    organization name.

## Review Focus

1. **Missing or blank mandatory values** (null family name, blank identifier) → clear exception naming the field,
   never a half-built object. Pinned in Tasks 3–5, 7–8.
2. **Caller mutates a list after construction** → the object is unaffected. Pinned in Task 5.
3. **Two versions of the same party** (same id, different name) → `equals`, same hash, one entry in a `HashSet`;
   adding the second to a manager is rejected as a duplicate. Pinned in Tasks 5–6.
4. **A role related to itself** (client role id == supplier role id) → rejected. Pinned in Task 8.
5. **Roles or relationships referring to unknown parties/roles** → rejected with `NoSuchElementException`, never
   stored. Pinned in Task 9.

---

### Task 1: Gradle build and library module

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `archetypes/build.gradle.kts`, Gradle wrapper files
  (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`)
- Test: `archetypes/src/test/java/dev/archetypes/BuildSmokeTest.java`

**Interfaces:**
- Produces: module `:archetypes` (Java library, `maven-publish`), test deps available to every later task.

- [x] **Step 1:** `git switch -c phase-1-2-parties`.
- [x] **Step 2:** Write `settings.gradle.kts` with only `rootProject.name = "enterprise-archetypes"`, then generate
  the wrapper with the local Gradle before any Java build script exists:
  `gradle wrapper --gradle-version <latest 9.x, ≥ 9.1> --distribution-type bin`. Expected: `./gradlew --version`
  prints that version. From here on use only `./gradlew`.
- [x] **Step 3:** Add `include("archetypes")` to `settings.gradle.kts`.
  Root `build.gradle.kts`: `group = "dev.archetypes"`, `version = "0.1.0-SNAPSHOT"` for all projects.
  `archetypes/build.gradle.kts`: plugins `java-library`, `maven-publish`; Java toolchain 25; `mavenCentral()`;
  test deps JUnit Jupiter (via BOM) + `junit-platform-launcher` runtime, AssertJ, jqwik;
  `tasks.test { useJUnitPlatform() }`; a `MavenPublication` named `library` from `components["java"]` with
  `artifactId = "archetypes"`.
- [x] **Step 4:** Write `BuildSmokeTest` with one test asserting `Runtime.version().feature()` is `25`.
- [x] **Step 5:** Run `./gradlew build`. Expected: `BUILD SUCCESSFUL`, 1 test passed.
- [x] **Step 6:** Run `./gradlew :archetypes:publishToMavenLocal`. Expected: `~/.m2/repository/dev/archetypes/archetypes/0.1.0-SNAPSHOT/` contains the jar.
- [x] **Step 7:** Tick Phase 1 items in `ROADMAP.md`. **Checkpoint:** stop for review, no commit.

### Task 2: Shared basics (`dev.archetypes.common`)

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/common/{UniqueIdentifier,ValidityPeriod,Country,RuleViolationException}.java`
- Test: `archetypes/src/test/java/dev/archetypes/common/{ValidityPeriodTest,ValidityPeriodProperties,CountryTest}.java`

**Interfaces:**
- Produces:
  - `interface UniqueIdentifier { String identifier(); }` (§4.6; not sealed: later chapters add product and order identifiers)
  - `record ValidityPeriod(Instant validFrom, Instant validTo)`; either may be null (= open-ended);
    `static final ValidityPeriod ALWAYS`; `static ValidityPeriod from(Instant)`; `static ValidityPeriod between(Instant, Instant)`;
    `boolean contains(Instant)` (inclusive from, exclusive to)
  - `record Country(String alpha2Code, String name)`: stand-in for ch 11's ISOCountryCode until Phase 4
  - `class RuleViolationException extends RuntimeException`, `RuleViolationException(String section, String message)`,
    `String section()`, message = `section + " " + message`

- [x] **Step 1: Write the failing tests**

```java
@Test @DisplayName("§4.7 validity can't end before it starts")
void rejectsReversedPeriod() {
    assertThatThrownBy(() -> ValidityPeriod.between(T2, T1)).isInstanceOf(IllegalArgumentException.class);
}
@Test void alwaysContainsAnything() { assertThat(ValidityPeriod.ALWAYS.contains(T1)).isTrue(); }
@Test void endIsExclusive() { assertThat(ValidityPeriod.between(T1, T2).contains(T2)).isFalse(); }

// ValidityPeriodProperties (jqwik)
@Property void containsEveryInstantInside(@ForAll long a, @ForAll long b, @ForAll long c) {
    // sort a, b, c into lo <= mid < hi as epoch seconds within ±10^10; then
    // ValidityPeriod.between(lo, hi).contains(mid) is true and contains(hi) is false
}

// CountryTest
@Test void requiresTwoUppercaseLetters() {
    assertThatThrownBy(() -> new Country("gbr", "United Kingdom")).isInstanceOf(IllegalArgumentException.class);
    assertThat(new Country("GB", "United Kingdom").alpha2Code()).isEqualTo("GB");
}
```

- [x] **Step 2:** `./gradlew :archetypes:test` → FAIL (classes don't exist).
- [x] **Step 3:** Implement the four types per the Interfaces block; validation in compact constructors.
- [x] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [x] **Step 5: Checkpoint.**

### Task 3: Identifiers and names (`dev.archetypes.party`)

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/party/{PartyIdentifier,RegisteredIdentifier,PersonName,OrganizationName,IsoGender}.java`
- Test: `archetypes/src/test/java/dev/archetypes/party/{PartyIdentifierTest,RegisteredIdentifierTest,PersonNameTest,OrganizationNameTest}.java`

**Interfaces:**
- Consumes: `UniqueIdentifier`, `ValidityPeriod` (Task 2)
- Produces:
  - `record PartyIdentifier(String identifier) implements UniqueIdentifier`; matches `[A-Za-z0-9-]+`; `static PartyIdentifier random()` (UUID)
  - `record RegisteredIdentifier(String identifier, String type /*nullable*/, String registrationAuthority, ValidityPeriod validity)`;
    deliberately not a `UniqueIdentifier` (§4.7)
  - `record PersonName(List<String> prefixes, String givenName /*nullable*/, List<String> middleNames, String familyName, String preferredName /*nullable*/, List<String> suffixes, List<String> uses, ValidityPeriod validity)`;
    `static PersonName of(String givenName, String familyName)`
  - `record OrganizationName(String name, String use /*nullable*/, ValidityPeriod validity)`; `static OrganizationName of(String name)`
  - `enum IsoGender { MALE, FEMALE, NOT_KNOWN, NOT_SPECIFIED }` (§4.12)

- [x] **Step 1: Write the failing tests**, one per rule:
  - `"§4.6 a party identifier is never blank"`: `new PartyIdentifier(" ")` → `IllegalArgumentException`
  - `"§4.6 a party identifier is alphanumeric"`: `"acme#1"` → `IllegalArgumentException`; `PartyIdentifier.random()` is accepted
  - `"§4.7 a registered identifier needs an issuing authority"`: null `registrationAuthority` → `NullPointerException` with message `"registrationAuthority"`
  - `"§4.15 family name is the only mandatory part of a person's name"`: null `familyName` → NPE; `PersonName.of(null, "Smith")` succeeds with empty lists and `ValidityPeriod.ALWAYS`
  - `"§4.16 an organization has a name"`: `OrganizationName.of(" ")` → `IllegalArgumentException`
- [x] **Step 2:** Run → FAIL.
- [x] **Step 3:** Implement per Interfaces; blank checks on mandatory strings, `List.copyOf` on lists.
- [x] **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 4: Addresses

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/party/{Address,GeographicAddress,TelecomAddress,EmailAddress,WebPageAddress,AddressProperties}.java`
- Test: `archetypes/src/test/java/dev/archetypes/party/AddressTest.java`

**Interfaces:**
- Consumes: `ValidityPeriod`, `Country`
- Produces:
  - `sealed interface Address permits GeographicAddress, TelecomAddress, EmailAddress, WebPageAddress { String address(); ValidityPeriod validity(); }` (§4.10)
  - `record GeographicAddress(List<String> addressLines, String city, String regionOrState, String zipOrPostCode, Country country, ValidityPeriod validity)`
  - `record TelecomAddress(String countryCode, String nationalDirectDialingPrefix, String areaCode, String number, String extension, String physicalType, ValidityPeriod validity)`
  - `record EmailAddress(String emailAddress, ValidityPeriod validity)`
  - `record WebPageAddress(String url, ValidityPeriod validity)`
  - Each record also has a constructor without `validity` that uses `ValidityPeriod.ALWAYS`.
  - `record AddressProperties(Address address, Set<String> uses)`: the book's association class on Party–Address (§4.10), holding its address here because Party holds a list of these.

- [x] **Step 1: Write the failing tests**:
  - `"§4.10.1 a geographic address has at least one line and a country"`: empty `addressLines` → IAE; null country → NPE
  - `"§4.10.2 a telecom address needs a number"`: null `number` → NPE; all other fields null is accepted
  - `"§4.10.3 an email address is user@domain"`: `"alice.example.com"` and `"@example.com"` → IAE; `"alice@example.com"` accepted, `address()` returns it
  - `"§4.10.4 a web page address is an absolute URL"`: `"not a url"` → IAE; `"https://acme.example"` accepted
  - `"§4.10 every address is used for at least one purpose"`: `new AddressProperties(email, Set.of())` → IAE
  - `GeographicAddress.address()` joins lines, city, region, postcode and country name with `", "`, skipping nulls
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement (URL check via `java.net.URI`, absolute and with a host). **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 5: Party, Person, Organization, signatures

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/party/{Party,PartyKind,Person,Organization,PartySignature,PartyAuthentication}.java`
- Test: `archetypes/src/test/java/dev/archetypes/party/{PersonTest,OrganizationTest,PartySignatureTest}.java`

**Interfaces:**
- Consumes: Tasks 2–4
- Produces:
  - `sealed interface Party permits Person, Organization` with `PartyIdentifier id()`, `String name()`, `String description()` (nullable),
    `List<RegisteredIdentifier> registeredIdentifiers()`, `List<AddressProperties> addresses()`, and
    `default PartyKind kind()` (switch on the sealed type)
  - `enum PartyKind { PERSON, ORGANIZATION }`
  - `record Person(PartyIdentifier id, PersonName personName, List<PersonName> otherPersonNames, IsoGender gender, LocalDate dateOfBirth /*nullable*/, String description, List<RegisteredIdentifier> registeredIdentifiers, List<AddressProperties> addresses) implements Party`
  - `record Organization(PartyIdentifier id, OrganizationName organizationName, List<OrganizationName> otherOrganizationNames, String description, List<RegisteredIdentifier> registeredIdentifiers, List<AddressProperties> addresses) implements Party`
  - Both: `static ... of(PartyIdentifier id, PersonName|OrganizationName name)` filling the rest with empty/null/`IsoGender.NOT_KNOWN`;
    `equals`/`hashCode` on `id` only
  - `interface PartyAuthentication {}` (§4.9 placeholder; host apps implement)
  - `record PartySignature(PartyIdentifier partyIdentifier, Instant when, String reason /*nullable*/, PartyAuthentication authentication /*nullable*/)` (§4.8)

- [x] **Step 1: Write the failing tests**:
  - `"§4.11 a person's name is their preferred name, else given and family name"`: `Person.of(id, PersonName.of("Alice", "Smith")).name()` is `"Alice Smith"`; with `preferredName` `"Ali"` it is `"Ali"`
  - `"§4.11 a person has exactly one gender value"`: null gender → NPE
  - `"§4.6 two versions of a party with the same identifier are the same party"`: two `Person`s with one id and different names are equal, have equal hash codes, and `new HashSet<>(List.of(a, b))` has size 1
  - `"§4.5 a party's lists can't be changed from outside"`: mutate the `ArrayList` passed as `addresses` after construction → `party.addresses()` unchanged; `party.addresses().add(...)` throws `UnsupportedOperationException`
  - `kind()` is `PERSON` / `ORGANIZATION`
  - `"§4.8 a signature names who signed and when"`: null `partyIdentifier` or `when` → NPE
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 6: PartyManager

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/party/{PartyManager,InMemoryPartyManager}.java`
- Test: `archetypes/src/test/java/dev/archetypes/party/InMemoryPartyManagerTest.java`

**Interfaces:**
- Produces (`interface PartyManager`, §4.23):
  - `void addParty(Party party)`: rejects an id already present with `RuleViolationException("§4.6", ...)`
  - `boolean deleteParty(PartyIdentifier id)`
  - `Optional<Party> findPartyByPartyIdentifier(PartyIdentifier id)`
  - `List<Party> findPartiesByRegisteredIdentifier(String identifier, String registrationAuthority)` (many, since these aren't unique)
  - `List<Party> findPartiesByName(String name)` (case-insensitive equality on `name()`)
  - `InMemoryPartyManager implements PartyManager`: insertion-ordered; not thread-safe (documented)

- [x] **Step 1: Write the failing tests**: add-then-find; delete returns true then false; `"§4.6 a party identifier is unique"` (adding a second version with the same id throws `RuleViolationException` whose `section()` is `"§4.6"`); `"§4.7 registered identifiers may be shared"` (two parties with the same VAT number are both found); find by name ignores case.
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 7: Role and relationship types (`dev.archetypes.partyrelationship`)

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/partyrelationship/{PartyRoleIdentifier,PartyRoleConstraint,PartyRoleType,PartyRelationshipConstraint,PartyRelationshipType}.java`
- Test: `archetypes/src/test/java/dev/archetypes/partyrelationship/{PartyRoleTypeTest,PartyRelationshipTypeTest}.java`

**Interfaces:**
- Consumes: `Party`, `PartyKind`, `UniqueIdentifier`
- Produces:
  - `record PartyRoleIdentifier(String identifier) implements UniqueIdentifier`; same format as `PartyIdentifier`; `static random()`
  - `record PartyRoleConstraint(PartyKind typeOfParty)`; `boolean canPlayRole(Party party)` (§5.7)
  - `record PartyRoleType(String name, String description, Set<PartyRoleConstraint> constraints)`; constraints non-empty (1..*);
    `boolean canPlayRole(Party party)`: true if any constraint allows (§5.6–5.7)
  - `record PartyRelationshipConstraint(String clientRoleTypeName, String supplierRoleTypeName)`;
    `boolean canFormRelationship(PartyRoleType client, PartyRoleType supplier)`: names equal on each side, sides not interchangeable
  - `record PartyRelationshipType(String name, String description, Set<PartyRelationshipConstraint> constraints)`; non-empty;
    `boolean canFormRelationship(PartyRoleType client, PartyRoleType supplier)`

- [x] **Step 1: Write the failing tests** using role types `Employer` (ORGANIZATION) and `Employee` (PERSON), relationship type `Employment` (client `Employer`, supplier `Employee`):
  - `"§5.7 only allowed kinds of party can play a role"`: Employee allows a Person, refuses an Organization
  - `"§5.6 a role type allows at least one kind of party"`: empty constraints → IAE
  - `"§5.7 a relationship type allows only its listed role pairs"`: (Employer, Employee) allowed; (Employee, Employer) refused; (Employer, Employer) refused
  - `"§5.6 a relationship type lists at least one role pair"`: empty → IAE
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 8: PartyRole, PartyRelationship, PartySummary

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/partyrelationship/{PartyRole,PartyRelationship,PartySummary}.java`
- Test: `archetypes/src/test/java/dev/archetypes/partyrelationship/{PartyRoleTest,PartyRelationshipTest,PartySummaryTest}.java`

**Interfaces:**
- Consumes: Task 7, `PartyIdentifier`
- Produces:
  - `record PartyRole(PartyRoleIdentifier id, PartyIdentifier party, PartyRoleType type)`; `equals`/`hashCode` on `id` (§5.3)
  - `record PartyRelationship(PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type)`; client ≠ supplier (§5.3; binary, see §5.4)
  - `record PartySummary(PartyIdentifier identifier /*nullable*/, PartyRoleIdentifier roleIdentifier /*nullable*/, String name, String address, String telephoneNumber /*nullable*/, String emailAddress /*nullable*/)`; name and address mandatory (§5.11)

- [x] **Step 1: Write the failing tests**: null fields → NPE for each mandatory component; `"§5.3 a relationship joins two different roles"` (same role id both sides → IAE); two `PartyRole`s with one id and different types are equal; `"§5.11 a summary always has a name and an address"` (blank name → IAE; null identifier accepted).
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 9: PartyRelationshipManager

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/partyrelationship/{PartyRelationshipManager,InMemoryPartyRelationshipManager}.java`
- Test: `archetypes/src/test/java/dev/archetypes/partyrelationship/InMemoryPartyRelationshipManagerTest.java`

**Interfaces:**
- Consumes: `PartyManager` (Task 6), Tasks 7–8
- Produces (`interface PartyRelationshipManager`, our addition; the book has none, see Decision 8):
  - `PartyRole assignRole(PartyIdentifier party, PartyRoleType type)`: unknown party → `NoSuchElementException`; `!type.canPlayRole(party)` → `RuleViolationException("§5.7", ...)`; else stores a role with a random id and returns it
  - `PartyRelationship formRelationship(PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type)`: unknown role → `NoSuchElementException`; `!type.canFormRelationship(clientRole.type(), supplierRole.type())` → `RuleViolationException("§5.7", ...)`; same relationship already recorded → `IllegalArgumentException` (Decision 7)
  - `Optional<PartyRole> findRole(PartyRoleIdentifier id)`
  - `List<PartyRole> rolesOf(PartyIdentifier party)`
  - `List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role)` (as client or supplier)
  - `InMemoryPartyRelationshipManager(PartyManager parties)`

- [x] **Step 1: Write the failing tests**: Acme hires Alice end to end (assign Employer to Acme, Employee to Alice, form Employment, `relationshipsOf` either role returns it); `"§5.7 an organization can't be an employee"` (throws, nothing stored, `rolesOf(acme)` unchanged); `"§5.7 roles must fit the relationship type"`; unknown party / unknown role → `NoSuchElementException`; a duplicate relationship → `IllegalArgumentException`.
- [x] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [x] **Step 5: Checkpoint.**

### Task 10: Terminal story v1

**Files:**
- Modify: `settings.gradle.kts` (add `include("example-terminal")`), `ROADMAP.md`
- Create: `example-terminal/build.gradle.kts`, `example-terminal/src/main/java/dev/archetypes/example/terminal/Story.java`
- Test: `example-terminal/src/test/java/dev/archetypes/example/terminal/StoryTest.java`

**Interfaces:**
- Consumes: the whole library's public API
- Produces: `public final class Story { public static void main(String[] args); static void run(PrintStream out); }`

- [x] **Step 1:** `example-terminal/build.gradle.kts`: plugin `application`, `mainClass = "dev.archetypes.example.terminal.Story"`, `implementation(project(":archetypes"))`, same toolchain and test deps as the library.
- [x] **Step 2: Write the failing test**: run `Story.run` into a `ByteArrayOutputStream` and assert the output, in order, contains lines starting with:
  `"1. Registered organization Acme Ltd"`, `"2. Registered person Alice Smith"`, `"3. Acme Ltd plays Employer"`,
  `"4. Alice Smith plays Employee"`, `"5. Employment formed: Acme Ltd (Employer) -> Alice Smith (Employee)"`,
  `"6. Refused: §5.7"` (trying to make Acme an Employee).
- [x] **Step 3:** Run `./gradlew :example-terminal:test` → FAIL.
- [x] **Step 4:** Implement `Story`: Acme with a GB geographic address and an email address; Alice with a telecom address; the role and relationship types from Task 7; one step per printed line, the refusal caught and printed as `"6. Refused: " + e.getMessage()`.
- [x] **Step 5:** `./gradlew build` → PASS; `./gradlew :example-terminal:run -q` prints the six lines.
- [x] **Step 6:** Tick Phase 2 in `ROADMAP.md` and set its current phase to 3. **Checkpoint:** report to the user; commit only if asked.
