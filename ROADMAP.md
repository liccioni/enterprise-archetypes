# Enterprise Archetypes: Roadmap

A Java implementation of the archetype patterns from *Enterprise Patterns and MDA: Building Better
Software with Archetype Patterns and UML* by Jim Arlow and Ila Neustadt (chapters 4–12).

Tick items off as they land, so this file shows where the project stands.

## Status

- **Current phase:** 0 (Design)
- **Last updated:** 2026-10-21

## Ground rules for agents

- **Design first.** No scaffolding or code until the user approves the written design (Phase 0).
- **Git:** commit only when the user asks. Never push to `main`; use a feature branch and a PR once a remote exists.
- **The book is copyrighted.** Read the chapters to get each model and its rules right, and write tests from
  them, but don't copy long passages into code, comments, docs or chat. Where to find it is in the agent memory
  and the session note; ask the user if you can't find it.
- Proposals below marked *(proposed)* are Claude's suggestions that the user has **not** confirmed yet.
  Confirm them during design.

## Phase 0: Design

- [x] Create repo and initial commit (`4c15d25`)
- [ ] Finish the brainstorming conversation (superpowers:brainstorming). Open question to the user:
      *learning the patterns by building them, or a real system they'll use them in?*
      The answer decides generic library vs. domain-shaped (the book's "pleomorphism").
- [ ] Settle: scope (all nine patterns, or a subset first), persistence (pure in-memory domain model vs. JPA etc.),
      API style, test approach
- [ ] Write the design doc: `docs/superpowers/specs/<date>-archetypes-design.md`, run the builder check, get user approval
- [ ] Write the implementation plan (superpowers:writing-plans)

## Phase 1: Build setup *(proposed)*

- [ ] Gradle 9.x wrapper (9.1 or later supports Java 25; installed Gradle 8.8 does not)
- [ ] Java 25 toolchain, JUnit 5, AssertJ
- [ ] Package layout: one package per archetype, e.g. `…archetypes.quantity`, `…archetypes.money`
- [ ] Build passes with an empty test

## Phase 2: Foundation *(proposed order)*

- [ ] Quantity (ch 10)
- [ ] Money (ch 11), builds on Quantity
- [ ] Rule (ch 12)

## Phase 3: Parties

- [ ] Party (ch 4)
- [ ] PartyRelationship (ch 5)
- [ ] Customer relationship management (ch 6)

## Phase 4: Products and orders

- [ ] Product (ch 7)
- [ ] Inventory (ch 8)
- [ ] Order (ch 9)

The proposed order puts Quantity, Money and Rule first because later patterns build on them.
Check this against the chapters before committing to it.

## Java approach *(proposed)*

- Records for immutable values (Money, Quantity, identifiers); `BigDecimal` for exact amounts
- Sealed interfaces for closed variants (e.g. Party → Person | Organization)
- Interfaces/abstract classes where the book expects domain-specific adaptation
- Unit tests derived from each chapter's model and rules
