# Phase 13: Rule playground Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Rules tab on the demo page where a rule set is built from blocks or text, evaluated, and each block shows why the result came out true or false — through the library, JPA, API, page and a Cucumber journey.

**Architecture:** The library gains `Rule.explain` and `RuleSet.explain`, which record one step per RPN term; `evaluate` is rebuilt on them. The app stores rule sets as `RuleSetJson` in a new `saved_rule_set` table and exposes parse, evaluate and CRUD endpoints. The page builds the block tree from the RPN terms (the same stack walk as `infix()`), so step N colours the block made from term N.

**Tech Stack:** Java 25, JUnit 6, AssertJ, Spring Boot 4.2 (Jackson 3), JPA on H2 with Flyway, plain JS page, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-23-rule-playground-design.md`

## Global Constraints

- Commit only when the user asks in that moment (CLAUDE.md); Conventional Commit messages (`feat:`, `test:`, `docs:`).
- One new migration, `V8__saved_rule_sets.sql`; JPA stays `ddl-auto=validate`.
- Errors on `/api/rules/*`: syntax error → 400 with `column`; type error → 400 with the library message; missing fact → 422 naming the fact; wrong fact kind → 400. On `/api/rule-sets`: unknown id → 404; name taken (POST or PUT) → 409. `RoleApiErrors` keeps its 409 for missing facts.
- Overrides belong to the rule set: the page edits `ruleSet.ruleOverrides` and sends an empty context override list.
- Page: no dependencies; every value goes in as text (`el`), every path segment through `enc`; truth never by colour alone.
- JaCoCo floors stay met: library 0.99/0.99, Spring 0.99/0.98, terminal 0.95/0.60; e2e floor raised to the new measurement in Task 5.

## Review Focus

1. A rule whose operand is a literal compared with a literal (`10 >= 5`) → explain records both literal steps and the comparison; blocks colour correctly (Task 1, Task 4).
2. A rule set where one rule is overridden and another names a fact the context lacks → 422 for the missing fact (no short-circuit), not a silent true (Task 1, Task 3).
3. Text with a syntax error typed after blocks were built → 400 with column, blocks unchanged (Task 3, Task 4).
4. Saving a rule set whose name another saved set already has, including on rename via PUT → 409, nothing changed (Task 2, Task 3).
5. Blocks → text → parse round trip for every operator, a negative decimal and a date literal gives the same terms (Task 4).

---

### Task 1: `Rule.explain` and `RuleSet.explain` in the library

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/rule/RuleExplanation.java`, `RuleSetExplanation.java`
- Modify: `archetypes/src/main/java/dev/archetypes/rule/Rule.java`, `RuleSet.java`
- Test: `archetypes/src/test/java/dev/archetypes/rule/RuleExplanationTest.java`, `RuleSetExplanationTest.java`

**Interfaces:**
- Produces: `record RuleExplanation(Proposition result, List<Step> steps)` with nested `record Step(int position, RuleTerm term, RuleElement value)`; `RuleExplanation Rule.explain(RuleContext)`; `record RuleSetExplanation(Proposition result, List<RuleOutcome> outcomes)` with nested `record RuleOutcome(String ruleName, boolean value, RuleOverride override, RuleExplanation explanation)` (override null when not overridden; explanation null when overridden); `RuleSetExplanation RuleSet.explain(RuleContext)`.

- [ ] **Step 1: Write the failing tests**
  - `RuleExplanationTest.recordsOneStepPerTermInOrder`: `isMember AND NOT isWeekend` with isMember true, isWeekend false → steps `[1 isMember true, 2 isWeekend false, 3 NOT true, 4 AND true]`, result `Proposition(rule name, true)`.
  - `recordsVariablesAndLiterals`: `quantityOrdered >= 10` with 12 → steps values `NumberVariable 12`, the literal's variable 10, `true`.
  - `resultMatchesEvaluate` (jqwik or a table over AND/OR/XOR/NOT and all six quantifiers): `explain(c).result()` equals `evaluate(c)`.
  - `throwsAsEvaluateDoes`: missing fact → `MissingFactException`; proposition where a variable belongs → IAE with the same message as `evaluate`; null context → NPE "context".
  - `RuleSetExplanationTest.oneOutcomePerRuleInOrder`; `anOverriddenRuleIsNotEvaluated` (outcome value = override, override set, explanation null, even when its facts are missing); `contextOverrideWinsOverTheSets`; `aMissingFactInAnyUnoverriddenRuleThrows` (rule order irrelevant); `resultMatchesEvaluate`; lists are unmodifiable.
- [ ] **Step 2: Run** `./gradlew :archetypes:test --tests '*RuleExplanationTest' --tests '*RuleSetExplanationTest'`. Expected: compile failure, `explain` not found.
- [ ] **Step 3: Implement** `explain` with the existing stack loop, appending a `Step` after each push; rewrite `evaluate` as `explain(context).result()`. `RuleSet.explain` builds outcomes with the existing override lookup; `evaluate` becomes `explain(context).result()`.
- [ ] **Step 4: Run** `./gradlew :archetypes:build`. Expected: PASS, floor 0.99/0.99 met.

### Task 2: Saved rule sets in JPA

**Files:**
- Create: `example-spring/src/main/resources/db/migration/V8__saved_rule_sets.sql`; `example-spring/src/main/java/dev/archetypes/example/spring/rule/SavedRuleSetEntity.java`, `SavedRuleSetRepository.java`, `SavedRuleSets.java`, `RuleSetSeeder.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/rule/SavedRuleSetsTest.java`

**Interfaces:**
- Produces: `@Service SavedRuleSets` with `record Saved(String id, String name, Instant savedAt, RuleSet ruleSet)`; `List<Saved> list()` (by name); `Optional<Saved> find(String id)`; `Saved save(RuleSet)` (name taken → `RuleViolationException` "a rule set named X is already saved"); `Saved replace(String id, RuleSet)` (unknown → `NoSuchElementException` "no rule set X"; name taken by another → `RuleViolationException`); `void delete(String id)` (unknown → NoSuchElement).
- Table `saved_rule_set(id varchar(36) primary key, name varchar(255) not null unique, rule_set clob not null, saved_at timestamp not null)`.

- [ ] **Step 1: Write the failing tests** in `SavedRuleSetsTest` (`@DataJpaTest`-style as the other JPA tests, flush and clear before re-reading): `savesAndReopensARuleSetWithItsOverrides` (equal `RuleSet` after reload, including a date literal and an override); `listsByName`; `refusesASecondSetWithTheSameName`; `replacesAndRefusesARenameOntoAnotherName`; `deletesAndRefusesUnknownIds`; `seedsTheTwoExamples` ("volume discount": `quantityOrdered >= 10`; "weekday member": rule `member` = `isMember AND NOT isWeekend`, rule `early` = `orderDate < @2027-01-01T00:00:00Z`).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*SavedRuleSetsTest'`. Expected: compile failure.
- [ ] **Step 3: Implement** the migration, entity (JSON via `RuleSetJson`), repository (`findByName`), service, and `RuleSetSeeder` (an `ApplicationRunner` that saves the two examples when absent, built with `RuleParser.parse`).
- [ ] **Step 4: Run** `./gradlew :example-spring:test`. Expected: PASS.

### Task 3: Rules API

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/RuleController.java`, `RuleSetController.java`, `RuleApiErrors.java`, `NewRuleText.java`, `RuleEvaluation.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/RuleApiTest.java`, `RuleSetApiTest.java`; extend `ApiErrorsScopeTest`

**Interfaces:**
- Consumes: `Rule.explain`, `RuleSet.explain` (Task 1); `SavedRuleSets` (Task 2); `RuleSetJson`, `RuleContextJson`.
- Produces: `POST /api/rules/parse` `{name, condition}` → `{name, terms}`; `POST /api/rules/evaluate` `{ruleSet, context}` → `{result, rules:[{name, value, override:{why, raisedBy}|null, steps:[{position, value}]|null}]}` (proposition step value boolean, number step value string, date step value ISO instant); `GET /api/rule-sets` → `[{id, name, savedAt}]`; `GET /api/rule-sets/{id}` → `{id, name, savedAt, ruleSet}`; `POST /api/rule-sets` `{ruleSet}` → 201 same shape; `PUT /api/rule-sets/{id}` `{ruleSet}` → 200; `DELETE /api/rule-sets/{id}` → 204.
- `RuleApiErrors`: `@RestControllerAdvice(assignableTypes = RuleController.class)`, `@Order(HIGHEST_PRECEDENCE)`: `MissingFactException` → 422 "context X has no fact Y" with property `fact`; `RuleSyntaxException` → 400 with property `column`.

- [ ] **Step 1: Write the failing tests**
  - `RuleApiTest`: `parsesARule` (strict JSON terms for `isMember AND quantityOrdered >= 10`); `aSyntaxErrorNamesItsColumn` (`isMember AND` → 400, `column` 13); `aTypeErrorIs400`; `evaluatesWithSteps` (strict JSON for the weekday-member set); `anOverriddenRuleHasNoSteps`; `aMissingFactIs422` (detail and `fact`); `aFactOfTheWrongKindIs400`.
  - `RuleSetApiTest`: list shows the two seeds; get by id; post → 201 then get; post same name → 409; put rename onto a seed's name → 409; put unknown → 404; delete → 204 then 404.
  - `ApiErrorsScopeTest`: a `MissingFactException` from a role controller is still 409.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*RuleApiTest' --tests '*RuleSetApiTest' --tests '*ApiErrorsScopeTest'`. Expected: FAIL (404 for the new paths).
- [ ] **Step 3: Implement** the controllers (request bodies read as `JsonNode`, converted with `RuleSetJson.ruleSet` / `RuleContextJson.context`), `RuleEvaluation` as the response view built from `RuleSetExplanation`, and `RuleApiErrors`.
- [ ] **Step 4: Run** `./gradlew :example-spring:build`. Expected: PASS, floor 0.99/0.98 met.

### Task 4: Rules tab on the demo page

**Files:**
- Modify: `example-spring/src/main/resources/static/index.html`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/DemoPageTest.java`

**Interfaces:**
- Consumes: the Task 3 endpoints; `/api/products`, `/api/role-types`, `/api/parties`.
- Produces (page functions, plain JS): `treeOf(terms)` → node tree, each node carrying the index of the term it came from; `termsOf(tree)` → terms (throws on an empty slot); `ruleText(terms)` → text in the parser's syntax (upper-case keywords, `= != > < >= <=`, `@instant`, full parentheses around AND/OR/XOR); `factsOf(ruleSet)` → `[{name, kind: "proposition"|"number"|"date"}]`.

- [ ] **Step 1: Write the failing tests**
  - `DemoPageTest.hasARulesTab` (tab button `data-tab="rules"`, panel present).
  - A node check, run as in Phase 12 (`node --check` plus a small script under `example-spring/src/test/resources/page/` that loads the functions): `treeOf` then `termsOf` returns the same terms for every operator, a negative decimal and a date literal; `ruleText` of those terms, parsed by `POST /api/rules/parse` in `RuleApiTest.parsesWhatThePageWrites` (fixed strings copied from the script's output), gives the same terms; `factsOf` marks a variable compared with a date literal as a date.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*DemoPageTest' --tests '*RuleApiTest'` and the node script. Expected: FAIL.
- [ ] **Step 3: Implement** the tab: Open menu (saved sets, price preconditions, role-type rule sets — opening copies), New, name box, Save/Delete (Save posts when new, puts when opened from a saved set); per rule a text box with Apply text and a block tree with a per-block menu (change to, wrap in AND/OR/NOT, remove → "?"); Add rule; facts form from `factsOf`; overrides row (rule, result, why, raised by party; one per rule, replaces) editing `ruleSet.ruleOverrides`; Evaluate (disabled while a slot is empty) colours each block from its step and labels it, overridden rules greyed with "overridden: true/false — why"; any edit clears the results; errors shown with `say`.
- [ ] **Step 4: Run** the same tests, then browse locally (`./gradlew :example-spring:bootRun`): build `isMember AND NOT isWeekend` from blocks, evaluate, see the labels; type a syntax error, see the column; save, reopen. Expected: as described.

### Task 5: Cucumber journey

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/rule-playground.feature`
- Modify: `build.gradle.kts` (e2e floor only)

**Interfaces:**
- Consumes: Task 3 endpoints via the existing `ApiSteps` (GET/POST/PUT/DELETE, JSON pointer checks).

- [ ] **Step 1: Write the scenarios**: a rule is parsed into terms; a syntax error names its column; a rule set is evaluated and each step's result is shown (pointer checks on `/rules/0/steps/2/value` etc.); an overridden rule is reported and not evaluated; a missing fact is refused with 422; a rule set is saved, listed, reopened, refused under a taken name (409) and deleted.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test`. Expected: all scenarios pass (add a step to `ApiSteps` only if one is missing).
- [ ] **Step 3: Measure** coverage from `example-e2e/build/reports/jacoco`; raise the e2e floor to the new line/branch figures rounded down to two places if they rose.
- [ ] **Step 4: Run** `./gradlew build`. Expected: PASS.

### Task 6: Roadmap

**Files:**
- Modify: `ROADMAP.md`

- [ ] **Step 1:** Add a "Phase 13: Rule playground" section (spec, plan, milestone, issues, what was built) and set the Status line to "built on the `rule-playground` branch".
- [ ] **Step 2: Run** `./gradlew build`. Expected: PASS.
