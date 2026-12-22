-- V5: party preferences (Phase 7y, Decision 2). A party's general preferences (§4.22) as hand-written JSON:
-- each preference's type and options, the chosen option and its weight with the whole unit. Null when the party
-- has none; customers' own preferences aren't stored, as the app stores no Customer.

alter table party add column preferences clob;
