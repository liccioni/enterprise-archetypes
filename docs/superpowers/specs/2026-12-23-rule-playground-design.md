# Phase 13: Rule playground — design

Date: 2026-12-23. Milestone "Phase 13: Rule playground", scoping issue #22.

## Intent

The user wants to *see the rules being used*. Today rules (ch 12) sit inside prices and role types and the demo
page only prints them as text. Phase 13 adds a **Rules** tab where you can:

1. build a rule **without typing**, from blocks, or type it as text — the two stay in step;
2. give the facts it needs and evaluate it; and
3. see **why** it came out true or false: the same blocks light up true or false, step by step.

Per the project rule, the feature goes through the whole Spring stack: library, JPA, API, demo page, Cucumber.

## Goals

- One picture for building and explaining: a rule is shown as a tree of blocks; after evaluation each block shows
  its own result.
- Text and blocks both edit the same rule: typing re-draws the blocks, editing blocks re-writes the text.
- A rule set (several rules, all must hold) with overrides (§12.14) can be tried: an override shows as such.
- Rule sets can be saved and reopened; the rules already stored on prices and role types can be opened as starting
  points.

## Non-goals

- Changing a price's or role type's stored rules from the playground (opening one copies it).
- ActivityRule (§12.18) on the page.
- Drag and drop. Blocks are edited with a small menu per block.
- A block library (Blockly or similar): the page stays plain JavaScript with no dependencies.

## Anti-goals

- Blocks and text disagreeing about the rule, or the colours disagreeing with the result the library gives.
- Truth shown by colour alone: every evaluated block also says "true"/"false" (or its value) in text.

## Approaches

1. **One rule tree for everything (chosen).** Blocks are the rule's tree; text and blocks edit the same terms;
   evaluation colours the same blocks. One picture, explanation sits on what you built.
2. Two panels: a builder that writes text plus a separate step list. Less work, but steps must be matched to
   blocks by eye.
3. A block library such as Blockly. Heavy, and against the page's no-dependency style.

The user chose 1 ("can't we have both?" → "do it").

## Design

### Library (`dev.archetypes.rule`)

- `Rule.explain(RuleContext context)` → `RuleExplanation`. Same checks and exceptions as `evaluate`
  (`MissingFactException`, `IllegalArgumentException` for a fact of the wrong kind). It records one `Step` per term,
  in the rule's RPN order: `record Step(int position, RuleTerm term, RuleElement value)`, position counted from 1,
  `value` the `Proposition` or `Variable` the term left on the stack (for a literal, its variable; for a name, the
  fact; for an operator, its result). `record RuleExplanation(Proposition result, List<Step> steps)`; `result`
  equals `evaluate(context)`. `evaluate` is rewritten on top of `explain` so the two cannot drift.
- `RuleSet.explain(RuleContext context)` → `RuleSetExplanation(Proposition result, List<RuleOutcome> outcomes)`,
  one outcome per rule in the set's order: `record RuleOutcome(String ruleName, boolean value, RuleOverride
  override, RuleExplanation explanation)`. An overridden rule has its `override` set (context overrides win over
  the set's, as `evaluate` does) and `explanation` null — it is not evaluated, exactly as today. `result` equals
  `evaluate(context)`; `evaluate` is rewritten on top of `explain`.

The tree is **not** a library type: the page builds it from the RPN terms with the same stack walk it already uses
for `infix()`. The trace's steps are in the same order as the terms, so step N colours the block made from term N.

### Storage (JPA)

- Flyway `V8__saved_rule_sets.sql`: table `saved_rule_set` (`id` UUID primary key, `name` unique not null,
  `rule_set` text not null — `RuleSetJson`, `saved_at` timestamp not null).
- `SavedRuleSetEntity` + Spring Data repository in the app. No library manager: saving rule sets is an app
  concern.
- A runner seeds two examples on start-up: "volume discount" (`quantityOrdered >= 10`) and "weekday member"
  (`isMember AND NOT isWeekend`, plus a date comparison such as `orderDate < @2027-01-01T00:00:00Z`).

### API (`/api/rules`, `/api/rule-sets`)

- `POST /api/rules/parse` `{name, condition}` → the rule as `RuleSetJson` writes a rule (`name`, `terms`).
  A syntax error is 400 ProblemDetail with `column` (`RuleSyntaxException` is already an `IllegalArgumentException`; a handler adds the column); a type error 400 with the library's message.
- `POST /api/rules/evaluate` `{ruleSet, context}` (both in the existing JSON forms, `RuleSetJson` and
  `RuleContextJson`; overrides inside them carry `raisedBy` as today) → `{result, rules: [{name, value,
  override: {why, raisedBy} | null, steps: [{position, value}] | null}]}`. A step's `value` is `true`/`false` for a
  proposition, the number (string) or instant for a variable. Missing fact → 422 naming the fact (only these controllers; `RoleApiErrors` keeps its 409); a fact of the
  wrong kind → 400.
- `GET /api/rule-sets` (id, name, savedAt; seeded and saved ones), `GET /api/rule-sets/{id}` (the rule set),
  `POST /api/rule-sets` `{ruleSet}` → 201 (name taken → 409), `PUT /api/rule-sets/{id}` (replace), `DELETE
  /api/rule-sets/{id}` → 204. Unknown id → 404.
- The page opens price and role-type rule sets through the endpoints it already uses (`/api/products/...`,
  `/api/role-types/...`), which already return `RuleSetJson`.

### Demo page (Rules tab)

```
Rules  [Open ▾ volume discount | weekday member | Widget price "10 or more" | Role "Employee" ...]  [New]
Rule set name [weekday member]                                   [Save] [Delete]
─ Rule "member" ───────────────────────────────────────────────
 Text: isMember AND NOT isWeekend                [Apply text]
 ┌ AND ─────────────────────── true ┐
 │ ┌ isMember ─ true ┐ ┌ NOT ─ true ┐ │
 │                    │ isWeekend false │
 └──────────────────────────────────┘
 [+ Add rule]
Facts: isMember [x]  isWeekend [ ]  quantityOrdered [ 12 ] (number ▾)
Overrides: rule [member ▾] result [true ▾] why [...] raised by [Alice ▾] [Add]
[Evaluate]  →  Rule set "weekday member": true
```

- Each block has a menu: change to AND / OR / XOR / NOT / a comparison (= ≠ > < ≥ ≤) / proposition / variable /
  number / date; wrap in AND / OR / NOT; remove (leaves an empty slot "?"). A comparison's two slots take a
  variable, number or date. Names and values are edited in place.
- Editing blocks re-writes the text box in the parser's own syntax (upper-case keywords, `>= <= !=`, dates as
  `@instant`), so "Apply text" round-trips. "Apply text" calls `/api/rules/parse`; a syntax error is shown with its
  column and the blocks are left as they were.
- Before evaluating, the page sends the blocks' terms to `/api/rules/evaluate`; the server's construction of the
  `Rule` is the type check, so a block tree that is not a valid rule shows the library's message. Evaluate is
  disabled while any slot is empty.
- Facts are derived from every rule's terms: a proposition gets a checkbox; a variable gets a value box and a
  kind picker (number by default; date when it is compared with a date literal).
- After evaluation each block shows its result as a label and colour (true green, false red, variables show their
  value); an overridden rule is greyed, labelled "overridden: true/false — why", and its blocks uncoloured.
  Any edit clears the colours.
- Overrides need a "raised by" party: the select lists parties from `/api/parties`; `when` is now.
- **Overrides belong to the rule set (my call).** The Overrides row edits the set's own `ruleOverrides`, so they
  are saved and reopened with it; overrides an opened price or role-type set already has appear in the same row and
  can be removed. The page sends an empty context override list. One override per rule: adding a second for the
  same rule replaces the first on the page, so the library's duplicate check is never hit. Context overrides (and
  their precedence over the set's) stay covered by the library's tests, not shown on the page.
- A rename that clashes on `PUT /api/rule-sets/{id}` is 409, as on POST.

### Cucumber

`features/journey/rule-playground.feature`: parse a rule (terms returned); a syntax error names its column;
evaluate with a trace (step results asserted by JSON pointer); an override is reported and its rule not evaluated;
a missing fact is 422; save, list, reopen, rename-conflict (409) and delete a rule set. JaCoCo floors stay where they
are or rise.

## Left to the builder

- Exact block styling, and how the menu is shown.
- Class and file names in the app, following the existing `web/`, `jpa/` and `rule/` packages.
- Whether `RuleExplanation`/`RuleSetExplanation` steps also expose a `toString` for the terminal example.
