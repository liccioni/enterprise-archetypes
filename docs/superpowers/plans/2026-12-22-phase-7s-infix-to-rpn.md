# Phase 7s: Infix-to-RPN Preprocessor for Rules Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let people write a rule in ordinary infix form, with parentheses and precedence, e.g.
`passengerIsEconomy AND (gold OR silver) AND weightKg <= 8`, and get back the same `Rule` the builder makes,
in the Reverse Polish Notation the engine evaluates.

**Why next:** §12.16 keeps the engine on RPN because it is quick to evaluate, and says that anyone who prefers
infix can add a simple preprocessor. Today every rule in the tests, the terminal story and the Spring app is
spelled out term by term with the builder, which is hard to read back. The preprocessor is self-contained: it
only produces `Rule`s, so nothing that already exists changes.

**Architecture:** One new public class, `RuleParser`, with `parse(String name, String infix)` returning a
`Rule`. Inside, a small tokenizer and a recursive-descent parser that emits `RuleTerm`s in postfix order as it
returns from each sub-expression (no explicit shunting-yard stack). Syntax errors are a new
`RuleSyntaxException`, an `IllegalArgumentException` that carries the column of the offending token. `Rule`,
`Operator` and the term records are not touched, so Phase 7r (ActivityRule) can change the package freely.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1 modelling, §5.2 core vs extras, §5.3 tests).
Phase 3 plan: `docs/superpowers/plans/2026-11-18-phase-3-rule.md`; Phase 7a plan:
`docs/superpowers/plans/2026-12-21-phase-7a-rule-literals.md` (the literals this parser must read).
Book: ch 12 §12.16 (RPN, the suggested preprocessor, and the suitable-for-upgrade example in both notations),
§12.12 (the operators). The book describes the preprocessor only in one sentence; the grammar below is ours.

## Global Constraints

Everything in the Phase 1–2, Phase 3 and Phase 7a plans' Global Constraints still applies. In addition:

- New files only, in `dev.archetypes.rule`: `RuleParser.java`, `RuleSyntaxException.java` and their tests.
  No change to existing types. No new dependencies.
- The parser's output must be a rule the existing type checker accepts; it never builds terms by hand that
  `Rule.builder` couldn't.
- **Git:** work on branch `phase-7s-infix-to-rpn` (made from `main` at `ebb7f8b`). **Never commit** unless the
  user asks in that moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls)

1. **Grammar** (lowest precedence first; `{}` is zero or more):
   ```
   rule       := or EOF
   or         := xor { OR xor }
   xor        := and { XOR and }
   and        := unary { AND unary }
   unary      := NOT unary | primary
   primary    := "(" or ")" | comparison | name
   comparison := operand quantifier operand
   operand    := name | number | date
   ```
2. **Precedence and associativity:** comparisons bind tightest, then NOT, AND, XOR, OR (the same order as
   Java's `!`, `&`, `^`, `|`). AND, XOR and OR are left-associative, so `a AND b AND c` is `a b AND c AND`.
   Comparisons don't chain: `x < y < z` is a syntax error, since a proposition can't be compared.
   Parentheses group propositions only; `(x) < 3` is an error.
3. **Name → Variable or Proposition by position.** A name directly followed or preceded by a quantifier is a
   `VariableName`; every other name is a `PropositionName`. The parser needs no list of declared facts, and the
   context still decides whether a variable is a number or a date, as today.
4. **Operator spellings:** AND, OR, XOR, NOT are words. Each quantifier has three spellings: a symbol
   (`=`, `!=`, `>`, `<`, `>=`, `<=`), the book's word (`EQUALTO`, `LESSTHANOREQUALTO`, …) and the Java enum name
   (`EQUAL_TO`, …, the form evaluated proposition names use). Keywords are upper case and case-sensitive, like
   the book's; `and` is just a name. All the keyword spellings are reserved and can't be fact names.
5. **Names** are Java identifiers (`Character.isJavaIdentifierStart/Part`), e.g. `quantityOrdered`. A fact whose
   name isn't an identifier can still be used through `Rule.builder`.
6. **Literal syntax (Phase 7a):** a number is `-?digits[.digits]`, read with `new BigDecimal(text)` so its scale is
   kept (`10.00` stays `10.00`). A date is `@` followed by an ISO-8601 instant, e.g. `@2026-12-04T09:00:00Z`, read
   with `Instant.parse`; the `@` keeps dates from looking like numbers. A literal must be a comparison operand.
7. **Errors:** every syntax error is a `RuleSyntaxException` (an IAE) whose message starts with `§12.16`, names
   the 1-based column and what was expected and found, e.g.
   `§12.16 expected ")" at column 12 but found end of input`; `column()` returns the column. This covers empty
   input, unknown characters, a bad number or date, a missing or extra parenthesis, trailing tokens, an operand
   missing on either side, a literal used as a proposition, chained comparisons, and two literals of different
   kinds compared (checked here so the column can be given, rather than left to the type checker). Null
   arguments → NPE naming the argument; a blank rule name → `Rule`'s own IAE.
8. **Nesting is bounded (review ruling).** Parentheses nest at most 256 deep; the 257th `(` is a
   `RuleSyntaxException` at its column, never a `StackOverflowError`. NOT is parsed by a loop that counts the
   NOTs, so any number of them (90 000 is tested) is fine and they don't count towards the depth.
9. **Names are BMP-only and never hide ignorable characters (review ruling).** Names are read `char` by
   `char`, so supplementary code points can't be in one. An identifier-ignorable character
   (`Character.isIdentifierIgnorable`, e.g. U+200B) ends a name and is refused as an unexpected character, so
   `AND\u200B` is an error, not a name. The message gives the code point, e.g. `U+200B`.
10. **No printer in the library.** Going from a rule back to infix isn't asked for; the property test has its own
   printer over its generated trees.

## Review Focus

1. **Precedence and associativity:** `a OR b AND c`, `NOT a AND b`, `a AND b AND c`, `a XOR b OR c` give the
   expected postfix. Pinned in Task 2 and by the property in Task 3.
2. **The book's example:** §12.16's infix suitable-for-upgrade rule parses to exactly `RuleTest.UPGRADE`'s terms.
   Pinned in Task 2.
3. **Variable vs proposition:** the same name is a variable next to a quantifier and a proposition elsewhere.
   Pinned in Task 2.
4. **Error columns:** each error case reports the column of the token at fault. Pinned in Task 2.
5. **Round trip:** for any generated tree, printing it (minimally or fully parenthesised) and parsing gives the
   postfix built directly. Pinned in Task 3.

### Task 1: Tokens and literals

**Files:** create `rule/RuleSyntaxException.java`, `rule/RuleParser.java`; test `rule/RuleParserTest.java`.

- [x] Write failing tests: a single proposition; `x >= 10` (number literal, scale kept for `10.00` and `-2.5`);
      `due < @2026-12-04T09:00:00Z`; each quantifier in all three spellings; null name or text → NPE naming it.
- [x] Run them and see them fail (no `RuleParser`); add the exception and a tokenizer plus a parser for
      `comparison | name`.
- [x] `./gradlew :archetypes:test`: green. Checkpoint.

### Task 2: Boolean operators, parentheses and errors

**Files:** modify `rule/RuleParser.java`; test `rule/RuleParserTest.java`.

- [x] Write failing tests: precedence and associativity (Review Focus 1); NOT and double NOT; parentheses
      overriding precedence; §12.16's example equals `RuleTest.UPGRADE`; a name as variable and proposition in one
      rule; the parsed rule evaluates like the builder's; whitespace is free. Errors with their column: empty
      text, blank text, an unknown character, a lone `!`, `-` with no digits, `1.` with no fraction, a bad date,
      `@` alone, a missing `)`, an extra `)`, trailing tokens, `a AND`, `AND a`, a literal alone, `10 AND a`,
      `x < y < z`, `(x) < 3`, `10 < @2026-01-01T00:00:00Z`.
- [x] Run them and see them fail; implement the grammar of Decision 1 and the errors of Decision 7.
- [x] `./gradlew :archetypes:test`: green. Checkpoint.

### Task 3: Round-trip property

**Files:** create `rule/RuleParserProperties.java`.

- [x] Property (jqwik): generate expression trees (propositions, comparisons of names and number/date literals,
      NOT, AND/OR/XOR) and, for each, print it to infix both minimally and fully parenthesised (choosing operator
      spellings at random), parse it, and check the terms equal a post-order walk of the tree.
- [x] Watch it fail against a deliberately wrong expectation once, then green.
- [x] Review fixes: failing tests for 5000 nested `(`, 90 000 NOTs and U+200B inside `AND` (StackOverflowError /
      silent name), then the depth cap, the NOT loop and the ignorable-character check (Decisions 8–9). The
      property also generates names starting with a keyword (`ANDROID`, `NOTE`), random whitespace, and
      sometimes no spaces around symbols and parentheses.
- [x] `./gradlew build -q`: green, coverage floors met. Checkpoint.

### Task 4: Close out

- [ ] Get an independent review of the branch against this plan's Review Focus.
- [ ] Tick Phase 7s on `ROADMAP.md`; ask the user before committing.
