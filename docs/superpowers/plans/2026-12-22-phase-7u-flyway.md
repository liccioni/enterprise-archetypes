# Phase 7u: Flyway Schema Migrations Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Spring app's schema comes from Flyway migrations instead of Hibernate's `create-drop`. A V1 baseline
creates exactly the tables the current JPA entities need, and Hibernate runs with `ddl-auto=validate`, so an entity
that no longer matches the migrations stops the app and fails the build.

**Why next:** #18 in the agreed order of extras, and it has to land before 7v (PartyRelationship, CRM and Inventory on
JPA) adds tables: from here on a new table is a new migration, not a side effect of a new entity. Phase 6's plan
(`2026-12-02-phase-6-spring-app.md`, Scope) deferred it.

**Architecture:** `example-spring` only; the library is untouched. Boot's Flyway starter runs
`src/main/resources/db/migration/V<n>__<what>.sql` against the datasource before the `EntityManagerFactory` is
built; Hibernate then validates its mapping against what Flyway made. `V1__baseline.sql` was generated from
Hibernate's DDL for the entities (JPA `schema-generation.scripts.*` in a throwaway test) and tidied by hand. H2 stays
in-memory, one database per application context.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §6 (the Spring app). Phase 6 Spring plan. Not a
book topic: everything here is **beyond the book**.

## Global Constraints

- Earlier plans' constraints apply (Phase 6's in particular: the library gains no dependency; entities stay inside
  the `Jpa…` managers); JaCoCo floors hold (library 99%/99%, Spring 99%/98%).
- **Git:** branch `phase-7u-flyway`, from `main` once 7t lands. Never commit unless the user asks.

## How to change the schema from now on

1. Change the entity.
2. Add `example-spring/src/main/resources/db/migration/V<next>__<what>.sql` (e.g. `V2__party_relationship.sql`) that
   brings the V1…V<n> schema to what the entity now needs. Name constraints `pk_<table>`, `fk_<table>_<parent>`,
   `uq_<table>`, as V1 does.
3. Run `./gradlew :example-spring:test`. `SchemaMigrationTest` lists the expected tables; add new ones there.
   A missing table or column, or a column of the wrong type, fails every Spring test at startup.

Never edit a migration that has shipped (Flyway checksums it); never set `ddl-auto` back to `update` or `create`.
To see the DDL Hibernate would want for a new entity, run a throwaway `@SpringBootTest` with
`spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create` and
`...scripts.create-target=<file>`, then tidy the result into the migration. Those properties only write a script; they skip
Hibernate's validation, so a clean start in that run says nothing about whether the migrations are right. Only the
normal test run, with `validate`, checks that.

## Decisions this plan makes (Claude's calls)

1. **Boot's starter, Boot's version.** `spring-boot-starter-flyway` (Boot 4 splits Flyway's auto-configuration into
   its own module, `spring-boot-flyway`; `flyway-core` alone would not be auto-configured). It brings Flyway 12.11.0.
   H2 support is in `flyway-core`, so no `flyway-database-*` module is needed.
2. **`ddl-auto=validate` in `application.properties`**, so it holds for `bootRun`, `@SpringBootTest` and
   `@DataJpaTest` alike (the slice runs Flyway too). Validation catches missing tables, missing columns, wrong
   column types and missing sequences; it does **not** catch extra columns, nullability, lengths or constraints, so
   V1 copies those from Hibernate's DDL rather than relying on validation for them.
3. **V1 is Hibernate's DDL, tidied, not redesigned.** Same tables, columns, types, nullability and H2 `enum` columns
   as `create-drop` made, so no entity changes and the round-trip tests prove the data still fits. The tidying:
   tables grouped by archetype with parents first, columns in reading order, inline constraints with stable names
   instead of Hibernate's hashed `FK…` names, comments on the address kinds. The `order_line_seq` sequence (step 50)
   is kept, since the `@SequenceGenerator` expects it.
4. **In-memory only; no file-DB profile.** The datasource URL already overrides from the command line
   (`--spring.datasource.url=jdbc:h2:file:./build/archetypes`) and Flyway would migrate such a database forward on
   each start, but whether the startup runner can replay the widget sale onto last run's data is untested. A
   persistent profile is not in this phase.
5. **Tests prove the wiring, not Flyway.** One `@SpringBootTest` checks V1 is recorded as applied, that
   `ddl-auto` is `validate`, and that the base tables are exactly the expected set; a second context, started with
   `spring.flyway.enabled=false`, must fail with Hibernate's `SchemaManagementException` ("missing table"), which
   shows validation is on. The existing round-trip and runner tests now run on the migrated schema unchanged.

## Review Focus

1. V1 against the entities: every column type, length, precision and nullability matches the generated DDL (the
   parts validation won't check).
2. The negative test depends on validation: under `create-drop` or `none` the Flyway-less context would start and
   the test would fail, so it can only pass while `validate` is on.
3. Hibernate's runtime temporary table (`hte_order_line`) is excluded from the table check by table type, not name.
4. The "How to change the schema" section is enough for 7v to add V2 without reading this phase's code.

### Task 1: Tests for the migrated schema
- [x] `schema/SchemaMigrationTest.java` (Decision 5), including that every `db/migration` file is applied and
      successful; observe it red under `create-drop` (4 of 4 failed).

### Task 2: Flyway and V1
- [x] Generate Hibernate's DDL with a throwaway test, tidy it into `db/migration/V1__baseline.sql` (Decision 3).
- [x] Add `spring-boot-starter-flyway`; set `ddl-auto=validate` (Decisions 1, 2). Existing tests and
      `WidgetSaleRunnerTest` pass unchanged; `./gradlew build` green, coverage floors met.

### Task 3: Close out
- [ ] Independent review; tick 7u on `ROADMAP.md`; ask before committing.
