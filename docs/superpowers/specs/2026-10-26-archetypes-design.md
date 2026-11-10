# Enterprise Archetypes: Design

- **Date:** 2026-10-26
- **Status:** complete after the builder check; the user delegated the remaining calls (2026-10-28)
  and hasn't reviewed it line by line. Get a yes from the user before writing any code.
- **Source:** *Enterprise Patterns and MDA: Building Better Software with Archetype Patterns and UML*,
  Jim Arlow and Ila Neustadt, chapters 4–12
- **Tracking:** `ROADMAP.md` at the repo root holds the phase checklist; this document holds the why and the how.

## 1. Intent

The user read this book long ago and has always wanted to see its archetype patterns working in real code.
This is a personal project with no deadline and no production users. Success means the patterns stop being
UML diagrams and become code the user can read, run and reuse.

It has two halves:

1. **A library** that implements the book's archetypes (Party, PartyRelationship, CRM, Product, Inventory,
   Order, Quantity, Money, Rule), faithful to the book's concepts and rules, written as idiomatic modern Java.
2. **Two runnable examples** that use several patterns together: a terminal story and a small Spring app.

The library is meant to be reused in the user's own future projects (Spring or otherwise), so it must stand
on its own, with no framework and no persistence inside it.

## 2. Goals, non-goals, anti-goals

**Goals**

- All nine archetypes, eventually, each true to the book's meaning and rules.
- Code a reader can hold next to the chapter and recognise, even where the Java shape differs from the UML.
- The book's rules captured as tests, so the test suite reads as executable notes on each chapter.
- Usable as a dependency from the user's own projects via `mavenLocal`.
- Every phase ends with something runnable, not just a passing build.

**Non-goals (for now)**

- Persistence, databases or JPA annotations inside the library.
- A web UI, REST API or any framework dependency inside the library.
- The book's optional extras on day one (see §5.2). They come later, one at a time.
- Publishing to Maven Central, signing or a release process. GitHub may come later.
- A class-for-class copy of the book's UML.

**Anti-goals: things that would make this a failure even if it works**

- The library depending on Spring, JPA or any other framework, even transitively.
- Long passages of the book copied into code, comments, docs or tests (see §7).
- The book's rules quietly changed to make the Java easier, without saying so.

## 3. Constraints

- **Java 25** (user's choice). Installed locally: OpenJDK 25.0.4.
- **Gradle 9.1 or later** is needed for Java 25; the locally installed Gradle 8.8 can't build it, so the
  build uses a Gradle wrapper.
- **The book is copyrighted and lives in the user's Apple Books library.** Reading it in place triggers a
  macOS privacy prompt on every access. Agents ask the user once, copy `OEBPS/html/` (which also contains
  `graphics/`) to `~/.cache/enterprise-archetypes/book/html/`, and read only from that copy (one exists as of
  2026-10-28). Never copy it into the repo; a `/tmp` copy gets wiped within days.
  The UML diagrams are images with no alt text, so details that appear only in diagrams have to be checked by
  looking at the image.
- **Git:** commit only when the user asks. Never push to `main`; feature branch and PR once a remote exists.

## 4. Decisions made by the user

| Topic | Decision |
|---|---|
| Purpose | Personal learning and exploration, not a product |
| Shape | Reusable library plus runnable examples |
| Style | Idiomatic modern Java over matching the UML class for class. The book defines what the model *means*; Java decides how it's written |
| Reuse | Framework-free; host apps pull it in as a dependency |
| How host apps use it | **The library owns the types.** Host apps use the library's concrete types as their domain model; their persistence entities live in the host app and map to and from those types at the edge |
| Scope per pattern | **Core first.** Each pattern starts as a tight core; the book's optional extras come later |
| Java version | 25 |
| Distribution | `mavenLocal` for now, maybe GitHub later |
| Build order | Shared basics → Party → PartyRelationship → Rule → Quantity → Money → CRM → Product → Order + Inventory → examples complete |
| Examples | Both a terminal story and a Spring app |

### Why this build order

Reading the chapters (2026-10-21) showed:

- Party (ch 4) needs nothing from later chapters except a country code on geographic addresses, which comes
  from the Money chapter (ch 11 §11.6). A small stand-in serves until Money exists.
- PartyRelationship (ch 5) has places where Rule can plug in (role requirements, relationship requirements,
  responsibilities, capabilities), but the book itself says the basic constraints should be the plain,
  non-Rule constraint classes (§5.7). So the Rule hooks are optional and can be wired in later.
- Rule (ch 12) is nearly self-contained: it needs dates, and possibly PartySignature (ch 4) for overrides.
- Money is a kind of Quantity and Currency a kind of Metric (ch 11), so Quantity comes first.
- CRM builds on PartyRole and PartyRelationship; Product needs Rule (price preconditions) and Money;
  Order needs Party, Product and Money; Inventory and Order refer to each other.

## 5. The library

### 5.1 Modelling approach

- **Immutable types throughout.** Value-like concepts (identifiers, names, addresses, Quantity, Money) are
  `record`s. Things with identity (a Party, a PartyRelationship) are also immutable: a change produces a new
  instance, keeping the same identifier. This follows from "the library owns the types": host apps rebuild
  library objects from stored fields, so every type must be constructible from plain values.
- **Sealed interfaces for closed families**, e.g. `Party` permits `Person` and `Organization`.
- **Host apps tailor archetypes with data and composition, not subclassing.** New kinds of role, relationship,
  product and so on are registered as data through the book's own type objects (e.g. a `PartyRoleType` named
  "Customer"). Extra fields the library doesn't have are added by wrapping a library type in the host app's
  own type (e.g. `record LoyalCustomer(PartyRole role, LoyaltyTier tier)`). Library types are not designed for
  subclassing, which keeps records and sealed types usable and keeps the book's rules from being bypassed.
  Where the book explicitly expects a behaviour to be supplied by the business (not just data), the library
  exposes a small interface for it.
- **Refer across archetypes by identifier, not by object.** A PartyRole or PartyRelationship holds
  `PartyIdentifier`s, not `Party` objects; an OrderLine holds a product's identifier, and so on. Because every
  type is immutable, holding objects would leave stale copies behind whenever one changes, and it would make
  mutual references such as Order and Inventory impossible to build. Values that belong wholly to one object
  (a Person's name, a Party's addresses) are held directly.
- **Equality for things with identity is by identifier.** Two versions of the same Party are `equals` and
  share a hash code; a record's field-by-field default is overridden for these types. Pure values
  (names, addresses, Quantity, Money) keep field-by-field equality.
- **Validation in two places.** A type's own invariants (a name isn't blank, a validity period doesn't end
  before it starts) are checked on construction, so an invalid object can't exist. Rules that need to look
  at other objects (§5.7: is this kind of party allowed to play this role?) are checked by the manager that
  creates or records the object, since only it can look the other objects up. Both reject with a clear
  exception.
- **`BigDecimal` for exact amounts** in Quantity and Money. No `double`.
- **`java.time`** for the book's `TimeDate` (ch 1 §1.8.1 says to map it to the host language's date type).
- **Validity periods** (`validFrom`/`validTo` in the book) become a small shared value type rather than
  repeated pairs of fields. This is a Java-side convenience; the meaning is the book's.
- **No framework annotations** of any kind in the library.
- **Collections of parties, products and so on.** The book has "manager" classes (e.g. PartyManager) that hold
  and look up instances. The library defines each as an interface plus a simple in-memory implementation.
  The examples and tests use the in-memory one; the Spring app provides its own backed by JPA.

### 5.2 Core vs. extras

Each pattern ships its core first. **The core is the chapter's central model and its rules: what the
chapter's main diagram and its "basic" constraints describe.** Everything the book presents as optional,
a variant, or a hook into another archetype is an extra.

For the first two patterns that means:

- **Party (ch 4) core:** Party with Person and Organization; PartyIdentifier (on a shared UniqueIdentifier
  base); RegisteredIdentifier; person and organisation names; the Address family (geographic, email,
  telecom, web) with the country-code stand-in; PartySignature and PartyAuthentication.
  **Extras, later:** Preferences, BodyMetrics, Party-to-Product links.
- **PartyRelationship (ch 5) core:** PartyRole and PartyRoleType; PartyRelationship and
  PartyRelationshipType; PartyRoleConstraint and PartyRelationshipConstraint; PartySummary.
  **Extras, later:** the Rule-based requirements, Responsibility and AssignedResponsibility, Capabilities.

For chapters 6–12, each phase's implementation plan draws the same line using the same rule, and lists the
core and extras explicitly before any code is written. For Product, note that Price's preconditions
use Rule and are core to pricing (ch 7 §7.22).

Extras are tracked in `ROADMAP.md` as they're identified and added later one at a time, each as its own
small piece of work. **No placeholder hooks are reserved for extras in the core.** PartyRelationship's core
ships without empty Rule slots; when Rule exists, wiring it into PartyRelationship is one of those later
extras, and the API grows then.

### 5.3 Tests

- Unit tests (JUnit 5 + AssertJ) derived from each chapter's model and rules. Each test's display name
  cites the book section it comes from (e.g. "§5.7 a role outside its allowed types is rejected"),
  so the suite reads as notes on the chapter. Citations only, never quoted passages.
- Property-based tests (jqwik) for the arithmetic and algebra in Quantity and Money (e.g. adding then
  subtracting the same amount gives back the original; mismatched units or currencies are refused),
  and wherever else a rule holds for all inputs.
- Where the Java departs from the book's UML in shape, a short comment says so and why. Where the Java
  would have to depart from the book's *rules*, stop and ask the user instead.

## 6. Examples

Both live outside the library module; the library never depends on them.

**Terminal story.** A plain Java program, no frameworks, that tells one small business story in steps and
prints what happens at each step: Acme is registered as an organisation, Alice is hired (a
PartyRelationship), and once Product, Money and Order exist, Alice orders three widgets priced in euros.
It starts as soon as Party and PartyRelationship exist and grows a chapter at a time, so each phase ends with
something runnable.

**Spring app.** A small Spring Boot app that persists the same kind of story with JPA. Its own entity classes
map to and from the library's types at the edge, exactly as the user's real projects will, and it backs the
library's manager interfaces with JPA. It is the proof that "the library owns the types" works in practice.
It comes once Party, Money, Product and Order exist. Behaviour can be shown through a startup runner, an
H2 console or a couple of endpoints; that choice is left to the builder.

## 7. Working with the book

- Read the relevant chapter (and look at its diagrams) before planning each phase.
- Write rules and tests from it in your own words. Cite sections by number; don't quote passages beyond a
  few words.
- Where the prose and a diagram seem to disagree, or the book is silent on something the code must decide,
  make the smallest reasonable choice and record it in a comment and in the phase's plan.

## 8. Build and project structure

- One Gradle build, Kotlin DSL, using a Gradle 9.x wrapper (9.1 or later), Java 25 toolchain.
- Three modules: `archetypes` (the library), `example-terminal`, `example-spring`.
- Inside the library, one package per archetype (e.g. `…archetypes.party`, `…archetypes.money`), plus a small
  shared package for the common basics (identifier base, validity period, country-code stand-in until Money).
- The library's only runtime dependencies are the JDK. Test dependencies: JUnit 5, AssertJ, jqwik.
- `publishToMavenLocal` publishes the library module only.

## 9. Claude's calls (not the user's decisions)

The user delegated these, or they were settled by Claude while writing this document. The user can override
any of them while reviewing.

1. Gradle with Kotlin DSL; JUnit 5, AssertJ and jqwik.
2. Three Gradle modules (library, terminal example, Spring example).
3. Immutable types throughout, including things with identity (§5.1).
4. A shared validity-period type in place of repeated `validFrom`/`validTo` pairs.
5. Manager classes as an interface plus an in-memory implementation.
6. Validation on construction, rejecting invalid state with exceptions.
7. Test names citing book sections.
8. The terminal story starts in Phase 2 and grows; the Spring app comes at the end.
9. Cross-archetype references by identifier; identity-based equality for things with identity;
   validation split between construction and managers (§5.1).
10. No placeholder hooks for extras; Rule's wiring into PartyRelationship is a later extra (§5.2).
12. Host apps tailor archetypes by registering type objects as data and wrapping library types, not by
    subclassing (§5.1). Decided by Claude on 2026-10-28 after the user handed remaining design calls over.
11. Planning is phase by phase: the first implementation plan covers Phase 1 (build setup) and Phase 2
    (shared basics, Party, PartyRelationship, terminal story v1). Each later phase gets its own plan,
    written after reading that phase's chapters, which is also when its core/extras line is drawn.

## 10. Left to the builder

- The exact Maven `groupId` and base package name. Pick something neutral and easy to rename.
- Exact library versions (latest stable that supports Java 25, including the Spring Boot version).
- The exception types used for rule violations, and whether factories or constructors do the validating,
  provided the choice is consistent across the library.
- How the Spring app shows its behaviour (§6).
- File and class layout within each package.
