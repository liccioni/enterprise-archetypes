# Phase 7r: ActivityRule Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An activity rule (§12.18, Figure 12.12): a rule that, when evaluated and true, runs a business activity,
e.g. the book's `sellPolicy()` guarded by `customerAge >= minimumAge` (§12.2). Evaluating it gives the same
proposition as the plain rule; the activity runs only when that proposition is true.

**Why next:** #15 in the agreed order of extras (ROADMAP Phase 7, batch 3, 7r).

**Architecture:** In `dev.archetypes.rule`: a new `Activity` functional interface and a new `ActivityRule` record
that holds a `Rule` and an `Activity`. Nothing existing changes: `Rule`, `RuleSet`, `RuleContext` and `RuleOverride`
are untouched, and no other module uses the new types.

**Tech Stack:** Java 25, Gradle, JUnit Jupiter, AssertJ, jqwik; JaCoCo floors (`build.gradle.kts`) apply.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5 (§5.1: tailor by composition, not
subclassing; where the book expects business-supplied behaviour, expose a small interface). Phase 3 plan:
`docs/superpowers/plans/2026-11-18-phase-3-rule.md`. Book: ch 12 §12.2 (activity rules as preconditions), §12.18
and Figure 12.12 (an image, `graphics/12fig12.gif`: ActivityRule specialises Rule, with `evaluate(RuleContext) :
Proposition` and an abstract `activity()`), §12.19–12.20 for how sets and overrides relate.

## Global Constraints

- Earlier plans' constraints apply. Changes stay in `dev.archetypes.rule`, in new files. No new package
  dependencies. Don't touch `RuleParser.java` / `RuleSyntaxException.java` (Phase 7s may add them).
- **Git:** branch `phase-7r-activity-rule` from `main`. Never commit unless the user asks in that moment.

## Decisions this plan makes (Claude's calls)

1. **Composition, not a subclass.** `Rule` is a record and can't be extended, and spec §5.1 says library types
   aren't for subclassing. So `ActivityRule(Rule rule, Activity activity)` wraps a rule; `name()` is the rule's.
2. **The activity is a functional interface,** `Activity.perform(RuleContext context)`. The book's `activity()` takes
   nothing, but a subclass there can read whatever it holds; here the activity is handed the context the rule held
   for, so it can act on the same facts (sell the policy to *this* customer) without capturing them separately.
   It returns nothing: what it does (record an event, call a service, build a new rule) is the host's business.
3. **On false, nothing runs.** `evaluate` returns the rule's proposition either way, so the caller still learns the
   result; the activity runs only when it is true.
4. **Order and count:** the rule is evaluated in full first; the activity runs at most once per `evaluate`, after
   that, and before the proposition is returned. If evaluation throws (a missing fact, a fact of the wrong kind),
   the activity doesn't run and the exception propagates unchanged.
5. **Exceptions from the activity propagate unchanged,** not wrapped. The rule's result is lost to the caller in
   that case, but it is known: the activity only runs when the result is true.
6. **Overrides are the rule set's business, as for `Rule`.** `ActivityRule.evaluate` ignores overrides in the
   context, exactly as `Rule.evaluate` does (§12.20: an override breaks a rule in a set). A host that wants an
   overridden result to trigger the activity evaluates the set and runs the activity itself; that is the book's
   "an if...then would do the same" (§12.18).
7. **Not a member of a `RuleSet`.** `RuleSet` holds `Rule`s; putting activity rules there would mean deciding
   whether a set runs its members' activities, which the book doesn't say. `rule()` gives the plain rule to put in
   a set if wanted.
8. **Determinism:** the library adds no state, clock or randomness; the same rule and context always give the same
   result and the same single call (or none). Whatever the activity does is up to it.
9. **Equality is the record's.** Two activity rules are equal when they hold the same rule and the same activity
   instance; lambdas compare by identity. Nothing in the library relies on it.

## Review Focus

1. A true rule runs the activity once, with the evaluated context; a false one never does. Pinned in Task 1.
2. A missing fact throws `NoSuchElementException` and the activity didn't run. Pinned in Task 1.
3. An exception from the activity reaches the caller unchanged. Pinned in Task 1.
4. An override in the context doesn't change the result or trigger the activity. Pinned in Task 1.
5. The result equals `rule.evaluate(context)` for any inputs (property). Pinned in Task 1.

### Task 1: Activity and ActivityRule

**Files:** create `rule/Activity.java`, `rule/ActivityRule.java`; test `rule/ActivityRuleTest.java`.

- [x] Write failing tests: null rule / activity → NPE naming them; `name()` is the rule's; true → activity runs
      once with the same context, result named after the rule; false → no call, false result; missing fact →
      `NoSuchElementException`, no call; the activity's exception propagates as-is; a context override for the
      rule doesn't trigger it; property: result equals the plain rule's for any `customerAge` and threshold, and
      the activity ran exactly when it was true.
- [x] Run them and see them fail (compilation); add the interface and the record.
- [x] `./gradlew :archetypes:test`: green.

### Task 2: Close out

- [ ] `./gradlew build -q` green, coverage floors met. Review, ROADMAP tick and commit are left to the user's session.
