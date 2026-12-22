# Phase 7w: Signatures with a Host-Specific PartyAuthentication Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Spring app stores and reloads a `PartySignature` that carries a `PartyAuthentication` (§4.8–4.9),
instead of refusing it on save as Phase 6 did. The app defines its own authentication shape, as §4.9 and the
library's `PartyAuthentication` Javadoc leave to the host; the library learns nothing about it.

**Why next:** #20 in the agreed order of extras, one of the Spring app extras Phase 6 identified ("storing
signatures that carry a host-specific PartyAuthentication"). Phase 6's plan records the refusal as built.

**Architecture:** In `dev.archetypes.example.spring.party`: a sealed interface `AppAuthentication extends
PartyAuthentication` with two records, `PasswordCheck(userId)` and `CertificateCheck(issuer, serialNumber)`.
In `dev.archetypes.example.spring.persistence.LibraryJson`, `signature(...)` writes an `AppAuthentication` as a
nested `"authentication"` object with a `"type"` field (the app's convention for sealed subtypes) and reads it
back; any other `PartyAuthentication` is still refused. Every signature the app stores goes through
`LibraryJson.signature` — order authorizations (`OrderEventsJson`) and rule overrides (`RuleSetJson`, inside a
price's preconditions) — so both paths gain it with no change of their own and no schema change (the signatures
live in JSON columns).

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.1 ("host apps tailor archetypes with
composition, not subclassing"; "where the book expects a behaviour supplied by the business, the library exposes a
small interface"). Phase 6 plan `docs/superpowers/plans/2026-12-02-phase-6-spring-app.md` (Decision 3, hand-written
JSON; "As built", the refusal). Book: ch 4 §4.8 (PartySignature's optional authentication), §4.9 (Figure 4.5,
PartyAuthentication as a placeholder; Figure 4.6, the general security mechanism).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%, Spring 99%/98%).
- **Nothing under `archetypes/` changes.** The library's `PartyAuthentication` stays an empty marker interface.
- **Keep to the signature path:** Phase 7o may change the order JSON in parallel; this phase touches only
  `LibraryJson.signature` and adds tests beside the existing ones, not the shared fixtures.
- **Git:** branch `phase-7w-signature-authentication`, from `main`. Never commit unless the user asks.

## What the book says, and where it stops

§4.8 lets a PartySignature optionally reference a PartyAuthentication that proves it authentic. §4.9 models
PartyAuthentication only as a placeholder: an agreed, trusted way to confirm a party is who it claims to be, which
may be a user ID and password, an in-house token or a certificate from a trusted third party, and which presumes a
security system (Figure 4.6). It gives no attributes and says nothing about storing one. Everything below is
**beyond the book**, and lives in the example app, not the library.

## Decisions this plan makes (Claude's calls)

1. **The app's authentication is a record of how the party was checked, not the check itself.** A sealed
   `AppAuthentication extends PartyAuthentication` permits two records, matching two of §4.9's examples:
   `PasswordCheck(userId)` — the party signed in with the account `userId`; and
   `CertificateCheck(issuer, serialNumber)` — the party presented the certificate `issuer` issued with that serial
   number (together they identify an X.509 certificate). In-house tokens are left out: a third kind would add
   nothing the two don't show.
2. **Security: no secrets, by construction.** Neither record has a field for a password, its hash, a token, a
   private key or the certificate itself; what is stored only identifies *how* and *as whom* the party was
   authenticated. The Javadoc says never to put a secret in these fields. Verifying a password or a certificate is
   the security system's job (Figure 4.6), done before the signature is made; the stored value is an audit fact,
   not a credential that could be replayed, so it needs no encryption at rest.
3. **Fields are required and non-blank**, checked on construction with the library's `Preconditions`, so a
   half-described check can't be stored. The time of the check is the signature's own `when`; no second instant.
4. **JSON shape:** `"authentication": {"type": "PasswordCheck", "userId": "..."}` or
   `{"type": "CertificateCheck", "issuer": "...", "serialNumber": "..."}`, the type being the record's simple name
   as elsewhere in the app's JSON. A signature without an authentication writes no `"authentication"` field, so
   stored JSON for such signatures is unchanged and old rows read back as before (absent or null → `null`).
5. **Refusals.** Saving a signature whose authentication is some other `PartyAuthentication` (not the app's)
   still throws `IllegalArgumentException` naming its class: the app can't know what to keep of a type it doesn't
   own. Reading an unknown `"type"` throws `IllegalArgumentException("unknown authentication type …")`, as the
   other sealed-type readers do.
6. **Equality:** the records compare field by field, so a reloaded `PartySignature` equals the saved one.
7. **The startup runner is unchanged.** Its story records no authorizations (`Authorization.NONE`), and the tests
   prove the round trip; adding signatures to the story isn't this phase's job.

## Review Focus

1. Nothing in `archetypes/` changed; `AppAuthentication` lives only in the app.
2. No field of either record can hold a secret's value by design; Javadoc says so.
3. Both kinds round-trip through JSON and through the database (an order's authorization), and through a rule
   override's signatures; a signature without an authentication writes the same JSON as before.
4. A foreign `PartyAuthentication` is refused on save; an unknown type is refused on load; blank fields are
   refused on construction.

### Task 1: AppAuthentication
- [x] Failing tests (`party/AppAuthenticationTest.java`) for the two records' required, non-blank fields
      (Decisions 1–3), then implement.

### Task 2: Signatures with an authentication as JSON
- [x] Failing tests (`persistence/LibraryJsonTest.java`) for round trips of both kinds, the unchanged JSON without
      one, the foreign-type and unknown-type refusals (Decisions 4–6), then implement in `LibraryJson`.
- [x] Rule overrides: `RuleSetJsonTest` round-trips an override whose signatures carry both kinds; its refusal
      test now uses a foreign authentication type explicitly.

### Task 3: Through the database
- [x] Failing test (`JpaOrderManagerTest`) that an order whose authorization's signatures carry both kinds
      survives save → clear → load. `./gradlew build` green, coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7w on `ROADMAP.md` and update Phase 6's "As built" note; ask before committing.
