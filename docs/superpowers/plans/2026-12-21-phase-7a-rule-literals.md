# Phase 7a: Literal Values in Rules Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a rule carry a fixed number or date, so a threshold like "10 or more" lives in the rule itself
instead of being added to every context it is evaluated against. Then move the widget volume price in the
terminal story, the Spring app and their tests over to it, and teach the Spring app's rule JSON the new terms.

**Why first:** it is the smallest extra on the roadmap. Building the 5b prices already ran into it: today every
caller pricing a widget has to add `volumeThreshold = 10` to its context, so the threshold is repeated in five
places and is part of each caller's job rather than part of the price.

**Architecture:** Two new `RuleTerm` records, `NumberLiteral` and `DateLiteral`, under a sealed `Literal`. The
type checker treats a literal as a variable operand. When a rule is evaluated, a literal becomes a variable named
after its value, so a result still reads in infix, e.g. `"(quantityOrdered GREATER_THAN_OR_EQUAL_TO 10)"`.
Contexts don't change.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1 modelling, §5.2 core vs extras, §5.3 tests).
Phase 3 plan: `docs/superpowers/plans/2026-11-18-phase-3-rule.md` (Decisions 1, 4, 5 are the ones this extends).
Book: ch 12 §12.14–12.17. The book has no literal values: its rules hold only propositions, variables and
operators, and every value comes from the context. This is an extension, and it is labelled as one.

## Global Constraints

Everything in the Phase 1–2 and Phase 3 plans' Global Constraints still applies. In addition:

- Changes stay in `dev.archetypes.rule`, plus the callers that use the volume threshold (`example-terminal`,
  `example-spring`, `archetypes` product tests). No new package dependencies.
- Existing rules, contexts and stored JSON keep working unchanged: this only adds term kinds.
- **Git:** work on branch `phase-7a-rule-literals` (made from `main` at `962c2a7`). **Never commit** unless the
  user asks in that moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls)

1. **Literals are rule terms, not facts.** `Literal` is a `RuleTerm`, never a `RuleElement`, so a context still
   holds only propositions and variables, and Phase 3 Decision 1 holds: a rule never carries a *stale* value,
   because a literal is part of the rule's definition, not a value that changes between evaluations.
2. **Typed like variables:** `NumberLiteral(BigDecimal value)` and `DateLiteral(Instant value)` (Phase 3
   Decision 4). Number literals compare by value, so a rule's `10` matches a context's `10.00`.
3. **Literals are variable operands to the type checker.** A quantifier takes any mix of variable names and
   literals. AND, OR, XOR and NOT still refuse them, and a rule can't end in one.
4. **What can be checked when built, is.** Two literals of different kinds compared directly (`10` vs a date) is
   an IAE at construction. A literal against a variable name can only be checked at evaluation, as today.
5. **Comparing two literals is allowed.** It gives a constant rule, which is useless but harmless; refusing it
   would be a rule the book doesn't have.
6. **Naming:** at evaluation a literal becomes a `NumberVariable` or `DateVariable` named after its value
   (`toPlainString()` for numbers, ISO-8601 for dates), so results read the same as today's.
7. **Builder:** `number(BigDecimal)`, `number(long)` and `date(Instant)`, next to `variable(String)`.
8. **Spring JSON:** two new term types, `{"type":"number","value":"10"}` and
   `{"type":"date","value":"2026-12-04T09:00:00Z"}`. Numbers are stored as strings so the scale survives.

## Review Focus

1. **A literal where a proposition belongs** (`AND` with a literal operand; a rule ending in a literal) → IAE
   at construction. Pinned in Task 2.
2. **Mixed kinds:** two literals of different kinds → IAE at construction; a number literal against a date
   variable → IAE at evaluation. Pinned in Task 2.
3. **Scale:** a literal `10` equals a context's `10.00`. Pinned in Tasks 1 and 3.
4. **No behaviour change for the widget price:** the stories print the same lines before and after Task 4.
5. **JSON round-trip** keeps a number literal's scale and a date literal's instant. Pinned in Task 5.

### Task 1: The literal terms

**Files:** create `rule/Literal.java`, `rule/NumberLiteral.java`, `rule/DateLiteral.java`; modify
`rule/RuleTerm.java` (permits `Literal`); test `rule/LiteralTest.java`.

- [ ] Write failing tests: a null value → NPE naming `value`; `NumberLiteral` equality is the record's (scale
      matters for equality, not for comparison); `asVariable()` gives a variable named after the value
      (`"10"`, `"2026-12-04T09:00:00Z"`), and a literal `10` compares equal to a variable holding `10.00`.
- [ ] Run them and see them fail; add the sealed `Literal` (with `Variable asVariable()`) and the two records.
- [ ] Run `./gradlew :archetypes:test`: green. Checkpoint.

### Task 2: Type checking and evaluation

**Files:** modify `rule/Rule.java` (type check, `evaluate`, `Builder`); test `rule/RuleTest.java`,
`rule/RuleProperties.java`.

- [ ] Write failing tests: `quantityOrdered >= 10` built with `number(10)` evaluates true for 12, true for
      `10.00` and false for 9, and its result is named after the rule; a date variable compared with a date
      literal; a literal operand to AND, a rule ending in a literal, and NOT applied to a literal → IAE at
      construction, each naming the position; a number literal compared with a date literal → IAE at
      construction; a number literal against a date variable → IAE at evaluation.
- [ ] Property (jqwik): for any `BigDecimal` x and n, the rule `x >= n` with `n` as a literal gives the same
      result as with `n` as a context variable.
- [ ] Implement. In the type checker, track a literal's kind alongside `Kind.VARIABLE` so two literals can be
      checked against each other; in `evaluate`, push `literal.asVariable()`.
- [ ] `./gradlew :archetypes:test`: green. Checkpoint.

### Task 3: The volume price in the library tests

**Files:** modify `archetypes/src/test/java/dev/archetypes/product/PriceTest.java`.

- [ ] Rewrite the volume rule as `variable("quantityOrdered").number(10).operator(GREATER_THAN_OR_EQUAL_TO)` and
      drop `volumeThreshold` from its contexts. Keep the test that a missing `quantityOrdered` fails loudly.
- [ ] `./gradlew :archetypes:test`: green. Checkpoint.

### Task 4: The terminal story and the Spring app

**Files:** modify `example-terminal/.../Story.java`, `example-spring/.../WidgetSaleRunner.java`,
`example-spring/src/test/.../product/ProductFixtures.java`.

- [ ] Same change as Task 3 in each; remove every `withVariable("volumeThreshold", ...)`.
- [ ] `./gradlew build`: green, and `StoryTest` and `WidgetSaleRunnerTest` pass unchanged (their expected lines
      are the proof the price didn't change). Checkpoint.

### Task 5: Literals in the Spring app's rule JSON

**Files:** modify `example-spring/.../rule/RuleSetJson.java`; test `.../rule/RuleSetJsonTest.java`.

- [ ] Write failing tests: a rule set with a number literal `10.00` and a date literal round-trips equal
      (scale kept); the JSON shows `"type":"number","value":"10.00"`; an unknown term type is still refused.
- [ ] Implement both directions. Product rows stored before this change hold no literals and still read.
- [ ] `./gradlew build`: green. Checkpoint.

### Task 6: Close out

- [ ] Get an independent review of the branch against this plan's Review Focus.
- [ ] Tick Phase 7a on `ROADMAP.md`; ask the user before committing.
