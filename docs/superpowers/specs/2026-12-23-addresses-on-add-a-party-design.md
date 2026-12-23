# Phase 12: Addresses on Add a party — design

Approved by the user on 2026-12-23 (short design, a small change).

## Why

The user created a party on the demo page and then couldn't place an order for it: an order needs a postal address
for each party (`NewOrder`: "party X has no postal address"), and the page gives no way to add one. Per the project
rule, the fix shows the library's addresses (§4.11–4.15) through the Spring app end to end.

## What exists

- `POST /api/parties` already accepts `addresses` (`NewParty.NewAddress`: GEOGRAPHIC, TELECOM, EMAIL, WEB_PAGE, with
  uses and an optional validity period), and JPA already stores them (`party_address`, V1).
- The page's Add a party form has no address fields and tells the user to use the API.
- `PartyView` doesn't show addresses, so the page can't tell whether a party can be ordered for.
- `PartyManager` has no way to change a stored party, so an address can't be added to an existing one.

## Goals

- Add a party with a postal address, a phone number and an email address from the page; each is optional, and the
  postal one is marked as needed for orders.
- See a party's addresses on its page.
- Add an address to an existing party, in the library, over the API and from the page.
- A Cucumber journey proving a party made through the API can be ordered for once it has a postal address.

## Non-goals

- Editing or removing an address; a party's addresses changing over time beyond what the validity period already
  says.
- Web page addresses on the page form (the API keeps accepting them).

## Approaches

1. **Page-only:** add fields to the form and send them in the existing `addresses` list. Cheapest, but parties that
   already exist (like ones the user made) stay unusable.
2. **Page plus add-to-existing (chosen):** the above, plus `PartyManager.addAddress` and
   `POST /api/parties/{id}/addresses`. A library change, but it's what the Phase 12 issue asks for and it fixes the
   user's existing parties.
3. **A general party update (replace the whole party):** more power than the demo needs, and it would have to
   re-check every rule a new party gets.

## Design

- Library:
  - `Party.withAddress(AddressProperties)` returns a copy with the address appended. Person and Organization each
    implement it.
  - `Party PartyManager.addAddress(PartyIdentifier, AddressProperties)` returns the updated party. An unknown or
    deleted party is `NoSuchElementException` "no party X". An address equal to one the party already has is refused:
    `IllegalArgumentException` "party X already has this address". Both managers.
- JPA: `JpaPartyManager.addAddress` appends to the entity's address collection. No migration needed.
- API:
  - `PartyView` gains `addresses`, a list of `AddressView(kind, text, uses, validFrom, validTo)`. `uses` is sorted.
    `text` is one readable line, e.g. "2 Mill Road, Manchester, M1 1AA, GB" or "+44 0 161 4960123".
  - `POST /api/parties/{id}/addresses` takes one `NewAddress` (the same shape `POST /api/parties` takes) and returns
    201 with the updated `PartyView`. An unknown party is 404 and a duplicate is 400; a malformed address is 400, as
    on create.
- Page:
  - Add a party gains a Postal address group (lines, city, post code, country), a Phone field and an Email field.
    The postal group is sent only when its first line is filled; a filled postal group needs city and country.
  - The party page gains an Addresses section listing them, with an "Add an address" form (postal, phone or email).
  - The intro text no longer says "through the API".
- Cucumber: `journey/addresses.feature` — add a party with addresses; add an address to an existing party; refused
  twice; unknown party 404; an order for a party that had none, refused and then accepted once it has a postal
  address.

## Calls made by Claude (the user can overrule)

- Duplicate addresses are refused rather than stored twice.
- The page takes a phone number as three small fields (country code, area code, number), matching
  `TelecomAddress`, rather than one field it would have to split.
- Address uses default to "home" for a person and "head office" for an organization on the Add a party form; the
  Add an address form has a uses field.

## Left to the builder

Layout of the form groups, wording of field labels, and how `text` joins empty parts (skip them).
