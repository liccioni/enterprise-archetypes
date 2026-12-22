# Phase 7q: Customer Preferences Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A party's expressed choice of, or liking for, one of a range of offered options (§4.22, Figures
4.14–4.16): `PreferenceType` names the range and its `PreferenceOption`s, a `Preference` picks exactly one of them,
optionally weighted. General preferences (dietary, say) belong to the Party; specific ones arise in a role, and for
CRM that role is the Customer. A customer answers which preferences are in force for it.

**Why next:** #14 in the agreed order of extras (ROADMAP Phase 7, batch 2), the last of batch 2; deferred since
Phase 5a ("preferences on a customer, a ch 4 extra") and the design spec §5.2 (Party extras).

**Architecture:** In `dev.archetypes.party`: records `PreferenceOption(name, description)`,
`PreferenceType(name, description, options, thing)` and `Preference(type, option, preferenceWeight)`;
`Party.preferences()`, with a `preferences` component on `Person` and `Organization`. In `dev.archetypes.crm`:
a `preferences` component on `Customer` for its role-specific ones, and `Customer.preferencesIn(Party)`. In
`example-spring`, `PartyMapper.toEntity` refuses a party with preferences.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.2 (Party extras). Phase 1–2 plan for the
party records; Phase 5a plan for `Customer`. Book: ch 4 §4.22; Figures 4.14–4.16 are images
(`graphics/04fig14.gif`, `04fig15.gif`, `04fig16.gif`); §5.3 for PartyRole.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold. `dev.archetypes.party` gains a dependency on
  `dev.archetypes.quantity` (for the weight); `quantity` depends on nothing in `party`, so no cycle.
- **Git:** branch `phase-7q-customer-preferences`, from `main` once 7p lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Preferences live where the book puts them: on the Party and on the role.** Figure 4.14 gives both Party and
   PartyRole 0..* Preferences. General ones go on `Person` and `Organization` (`Party.preferences()`), beside
   addresses and registered identifiers, which the book composes the same way. The role-specific ones go on
   `Customer`, which is this library's Customer PartyRole (it already carries the role's own attribute,
   `customerValue`). `PartyRole` itself doesn't change: the relationship manager has no way to update a role, and
   preferences for other roles aren't needed yet.
2. **Old constructors stay.** `Person`, `Organization` and `Customer` keep a constructor without preferences
   (empty list), as `ProductInstance` kept one when 7c added `batch`, so existing callers, stories and Spring
   fixtures don't change.
3. **`PreferenceType(name, description, options, thing)`:** name required, description optional, one or more
   options (1..*) with distinct names (an option is picked by name), kept as an immutable list in the given order.
   `thing` is the optional `UniqueIdentifier` of the product or service the type concerns (the `<<o>>` link);
   `option(name)` looks an option up.
4. **`Preference(type, option, preferenceWeight)`:** the option must be one of the type's (§4.22: exactly one
   option from the type's range), else IAE citing §4.22. The weight is an optional `Quantity` (the book's type;
   `Units.ONE` for a plain score); `optionName()` and `optionDescription()` are the book's operations. A
   two-argument constructor leaves the weight out.
5. **Several preferences of one type are allowed** on one owner: the book's weight exists to settle conflicts
   between expressed preferences, so the model doesn't forbid them.
6. **`Customer.preferencesIn(Party party)`:** the customer's own preferences, then the party's general ones whose
   type the customer has no preference for: the specific context overrides the general one type by type. Types
   match by name and `thing`, not record equality, so a role's type offering other options still overrides. The
   party must be the one playing the role, else IAE citing §4.22.
7. **Spring:** preferences aren't stored. `PartyMapper.toEntity` throws IAE for a party with preferences, as
   `LibraryJson.signature` refuses an authentication, rather than dropping them silently: a preference's `thing`
   is an open `UniqueIdentifier` and its weight a `Quantity`, neither of which the app has a column shape for yet.
   Storing them can come with the JPA work (7u/7v). Customers aren't persisted at all, so nothing else changes.
8. **Not in this phase:** preferences on other `PartyRole`s, picking between conflicting preferences by weight,
   linking options to product features (§7.10), and a story step.

## Review Focus

1. A preference whose option isn't in its type's range → IAE starting "§4.22". Pinned in Task 1.
2. A type with no options, or two options of one name → IAE. Pinned in Task 1.
3. Customer-specific preferences override the party's general ones per type, and the party's others still show;
   a different party → IAE. Pinned in Task 3.
4. Old constructors give empty preferences; equality of parties is still by identifier only. Pinned in Task 2.
5. Spring: parties without preferences round-trip as before; with preferences → IAE, nothing silently lost.

### Task 1: PreferenceOption, PreferenceType, Preference
- [x] Failing tests (`party/PreferenceTest.java`) for Decisions 3–5, then implement.

### Task 2: Preferences on Person and Organization
- [x] Failing tests in `party/PersonTest.java` and `party/OrganizationTest.java`, then add the components,
      `Party.preferences()` and the old constructors.

### Task 3: Preferences on Customer
- [x] Failing tests (`crm/CustomerPreferencesTest.java`) for Decision 6, then implement.

### Task 4: Spring
- [x] Failing test in `PartyMapperTest` that a party with preferences is refused, then implement.
      `./gradlew build` green, coverage floors met.

### Task 5: Close out
- [ ] Independent review; tick 7q on `ROADMAP.md`; ask before committing.
