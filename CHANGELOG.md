# Changelog

## [0.17.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.16.1...v0.17.0) (2027-01-02)


### Features

* back office page for role and relationship types ([fa0e6ee](https://github.com/liccioni/enterprise-archetypes/commit/fa0e6ee53f753c994d7bccde265daa69d739ee38))
* list role types, relationship types and a party's relationships ([aa7f8c1](https://github.com/liccioni/enterprise-archetypes/commit/aa7f8c1ee4bde5eac94657213ed3436ea27a7a62))


### Bug Fixes

* tidy the roles page follow-ups ([5026779](https://github.com/liccioni/enterprise-archetypes/commit/50267790538b946944296833955461466448de47))

## [0.16.1](https://github.com/liccioni/enterprise-archetypes/compare/v0.16.0...v0.16.1) (2027-01-02)


### Bug Fixes

* seed the kitchen demo before the app serves requests ([5c0237f](https://github.com/liccioni/enterprise-archetypes/commit/5c0237f3d3033c26fe4fe436c50a05b9a40739bf))

## [0.16.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.15.0...v0.16.0) (2027-01-02)


### Features

* kitchen checklist and alerts pages ([976001c](https://github.com/liccioni/enterprise-archetypes/commit/976001c28e3c2121f49e68a38bf23dd67ef2b519))
* kitchen overview and site pages ([4326625](https://github.com/liccioni/enterprise-archetypes/commit/432662568819046738d8773a935b32194bc0335c))

## [0.15.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.14.0...v0.15.0) (2027-01-02)


### Features

* kitchen alerts, overview and readings over time ([818c614](https://github.com/liccioni/enterprise-archetypes/commit/818c6145d6f6b343533daacff4b15c8a8cf320a6))
* record kitchen checklist runs and sign them off ([4bd8842](https://github.com/liccioni/enterprise-archetypes/commit/4bd884289c8d95488b9667ceb2f2676cd9b2e0bc))
* seed the kitchen demo ([49d433a](https://github.com/liccioni/enterprise-archetypes/commit/49d433a9d9987ff8ba258b6c71f0fbfe33df1a34))

## [0.14.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.13.0...v0.14.0) (2027-01-02)


### Features

* add example-kitchen with its schema ([a6c37d0](https://github.com/liccioni/enterprise-archetypes/commit/a6c37d04b2395ce65729ca0729b201a37c6f9b85))
* kitchen sites, staff and checklists ([fbdd4b4](https://github.com/liccioni/enterprise-archetypes/commit/fbdd4b4458a8dd2f5bcbc723a519ff61ff2fb13b))


### Bug Fixes

* an over-long kitchen name is a bad request, not a conflict ([5748446](https://github.com/liccioni/enterprise-archetypes/commit/57484461cb13adda27b265111c5d6409554c4be0))
* kitchen conflicts decided by the database are 409 ([4bb53e0](https://github.com/liccioni/enterprise-archetypes/commit/4bb53e0df7924669bfca4859063440d8ee2fd0c7))

## [0.13.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.12.4...v0.13.0) (2027-01-02)


### Features

* make the slot sale horizon configurable ([ef09ac8](https://github.com/liccioni/enterprise-archetypes/commit/ef09ac8c78d332bda55b48b72bbca039cc8bfe62)), refs [#144](https://github.com/liccioni/enterprise-archetypes/issues/144)

## [0.12.4](https://github.com/liccioni/enterprise-archetypes/compare/v0.12.3...v0.12.4) (2027-01-02)


### Bug Fixes

* a line amended to another product keeps only its receiver ([a31dbe4](https://github.com/liccioni/enterprise-archetypes/commit/a31dbe4f7fdb5b556d4149f85bc49b7fb57511fe)), refs [#139](https://github.com/liccioni/enterprise-archetypes/issues/139)
* serve each product's waiting list on its own and lock stocked slots ([ad52e01](https://github.com/liccioni/enterprise-archetypes/commit/ad52e01cbdad6a7f2fd84746e87d6bbca1e05363)), refs [#138](https://github.com/liccioni/enterprise-archetypes/issues/138)

## [0.12.3](https://github.com/liccioni/enterprise-archetypes/compare/v0.12.2...v0.12.3) (2027-01-02)


### Bug Fixes

* money tools follow-ups — rate races, identity conversion, ending a rate, card digit checks, page polish ([eb665cd](https://github.com/liccioni/enterprise-archetypes/commit/eb665cde2b0efd3066f67f0c592872da353d10f3)), refs [#114](https://github.com/liccioni/enterprise-archetypes/issues/114) [#115](https://github.com/liccioni/enterprise-archetypes/issues/115) [#116](https://github.com/liccioni/enterprise-archetypes/issues/116) [#117](https://github.com/liccioni/enterprise-archetypes/issues/117) [#118](https://github.com/liccioni/enterprise-archetypes/issues/118) [#119](https://github.com/liccioni/enterprise-archetypes/issues/119) [#120](https://github.com/liccioni/enterprise-archetypes/issues/120)
* quantity tools follow-ups — unit reference checks, quote currency, small cost rates, units page polish ([8e94426](https://github.com/liccioni/enterprise-archetypes/commit/8e9442637619cc5d36cd513be5085d98a5c6de04)), refs [#132](https://github.com/liccioni/enterprise-archetypes/issues/132) [#133](https://github.com/liccioni/enterprise-archetypes/issues/133) [#134](https://github.com/liccioni/enterprise-archetypes/issues/134) [#135](https://github.com/liccioni/enterprise-archetypes/issues/135)

## [0.12.2](https://github.com/liccioni/enterprise-archetypes/compare/v0.12.1...v0.12.2) (2026-12-28)


### Bug Fixes

* serve the waiting list when someone looks, not on a timer ([e317bd2](https://github.com/liccioni/enterprise-archetypes/commit/e317bd25f359738b7f50198e674e8d457c9fa296))

## [0.12.1](https://github.com/liccioni/enterprise-archetypes/compare/v0.12.0...v0.12.1) (2026-12-28)


### Bug Fixes

* Phase 16b/17 follow-ups — amendments, history, slots and the waiting list ([edf191b](https://github.com/liccioni/enterprise-archetypes/commit/edf191b6179f7df9c2cc40bbf3a0252cdd3747c8))

## [0.12.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.11.0...v0.12.0) (2026-12-28)


### Features

* quantity tools — units, conversions, rounding, cost per unit, products sold by measure ([33098f8](https://github.com/liccioni/enterprise-archetypes/commit/33098f848082dd7f102bed35ba25632f7920dd22))

## [0.11.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.10.1...v0.11.0) (2026-12-28)


### Features

* money tools — exchange rates, orders in another currency, payment methods ([4f87f74](https://github.com/liccioni/enterprise-archetypes/commit/4f87f7484698817fb9da57baec71d09b349f6ac1))


### Bug Fixes

* money tools review — rate precision, card number never echoed, rate end dates, fresh payment amount ([7b08bfc](https://github.com/liccioni/enterprise-archetypes/commit/7b08bfc181740799f3fca1b63b9c7f30048d0ccd))

## [0.10.1](https://github.com/liccioni/enterprise-archetypes/compare/v0.10.0...v0.10.1) (2026-12-28)


### Bug Fixes

* order page offers only what the library allows ([62d2f2b](https://github.com/liccioni/enterprise-archetypes/commit/62d2f2b16cc26451d7222277f0ff311847d717b7))

## [0.10.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.9.0...v0.10.0) (2026-12-28)


### Features

* the rest of the order events ([4513002](https://github.com/liccioni/enterprise-archetypes/commit/451300236c9118b163ae8894fa180c718ad6188a))

## [0.9.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.8.1...v0.9.0) (2026-12-28)


### Features

* service inventory with bookable slots ([fa95a11](https://github.com/liccioni/enterprise-archetypes/commit/fa95a115d437fc9825929628d3f3d878500cfca2)), refs [#72](https://github.com/liccioni/enterprise-archetypes/issues/72)

## [0.8.1](https://github.com/liccioni/enterprise-archetypes/compare/v0.8.0...v0.8.1) (2026-12-28)


### Bug Fixes

* phase 16 follow-ups from the final review ([d027a7c](https://github.com/liccioni/enterprise-archetypes/commit/d027a7cf4cc9e42847fabc90fcc183e055882d18)), refs [#73](https://github.com/liccioni/enterprise-archetypes/issues/73)

## [0.8.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.7.0...v0.8.0) (2026-12-28)


### Features

* goods inventory tied to orders ([4c8ac9c](https://github.com/liccioni/enterprise-archetypes/commit/4c8ac9c875bf12a415d5caf97da5ada1aec7c25c))

## [0.7.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.6.0...v0.7.0) (2026-12-24)


### Features

* clean and light back office, overview page and rules fixes ([f78f1ce](https://github.com/liccioni/enterprise-archetypes/commit/f78f1ceb333c485ec53d1d28342c33741c71076d))
* overview page with counts and recent cases ([3082d1a](https://github.com/liccioni/enterprise-archetypes/commit/3082d1a616ffc66b2aec61c8a1833b95f9a925c9))


### Bug Fixes

* keep the rules playground when leaving the Rules page ([e7a47fa](https://github.com/liccioni/enterprise-archetypes/commit/e7a47faffc376dccdd5d260ca3d8b5df5e54bfd8))
* readable dark mode, blue badges and honest overview tiles ([8d54552](https://github.com/liccioni/enterprise-archetypes/commit/8d545521615c4353bc08968bf86a3fa106f26256))
* show the rules evaluation result next to the Evaluate button ([a83d192](https://github.com/liccioni/enterprise-archetypes/commit/a83d192a989dddfd1ab7b68b1cb5f8922897d0ac))

## [0.6.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.5.0...v0.6.0) (2026-12-24)


### Features

* CRM customer service cases (Phase 15) ([ec79d55](https://github.com/liccioni/enterprise-archetypes/commit/ec79d552cf15cca1b9277afe2808c3e6281e851e))
* customer service case API ([ccf8e4c](https://github.com/liccioni/enterprise-archetypes/commit/ccf8e4cfc63441a388ff3c8d278e1b4275c7434d))
* customer service case page ([33e263f](https://github.com/liccioni/enterprise-archetypes/commit/33e263f08c76080833b614a0de6f443566b23797))
* customer service cases table and new case form ([5e9b88b](https://github.com/liccioni/enterprise-archetypes/commit/5e9b88b4f2c197940bc29c6640cf8df3d9d9ad04))
* customer service demo data and roles by type ([76b6fa2](https://github.com/liccioni/enterprise-archetypes/commit/76b6fa267e69e03b2e4b927a3b097c478b4a6f57))
* customer service journey and docs ([53ac312](https://github.com/liccioni/enterprise-archetypes/commit/53ac3128aa0a9abb215625b2ce7fa9965d12fac7))
* typed client for customer service cases ([d95090d](https://github.com/liccioni/enterprise-archetypes/commit/d95090d73046730060d7e126530fa457aad1beda))


### Bug Fixes

* case page shows every field the API sends ([d278183](https://github.com/liccioni/enterprise-archetypes/commit/d27818364f0914ec12198dc14b6e2c3cae4a28db))
* route between representatives only and safe topic names ([59e6842](https://github.com/liccioni/enterprise-archetypes/commit/59e6842c5966bc40af76ea4a4919f5c7355b92f8))

## [0.5.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.4.0...v0.5.0) (2026-12-24)


### Features

* back-office UI replaces the demo page ([95c7d72](https://github.com/liccioni/enterprise-archetypes/commit/95c7d723714fa7a037bdcbb4bde1adf6bd03d57e))
* example-web module with the back-office shell ([ace80b0](https://github.com/liccioni/enterprise-archetypes/commit/ace80b01cc1e058291e869ed8bddece5e58b9647))
* list endpoints for parties, products and orders ([d44588c](https://github.com/liccioni/enterprise-archetypes/commit/d44588cbef7e6b0de4e588085d204b54464709ec))
* orders table, new order and lifecycle actions ([507f7a4](https://github.com/liccioni/enterprise-archetypes/commit/507f7a4353c1ac0e9948c13bc35c5b85991c44ff))
* parties table and add-party form ([3059f26](https://github.com/liccioni/enterprise-archetypes/commit/3059f264d9462e25b5f4bac7cee0abb9f0ba3b5b))
* party details with addresses, roles and orders ([e2b4353](https://github.com/liccioni/enterprise-archetypes/commit/e2b4353da05d8f7eb60c2973560a14800a06fdc6))
* products table, prices and quotes ([a3b46e6](https://github.com/liccioni/enterprise-archetypes/commit/a3b46e6d090a3a5e5acb69c22dc4ab1053c4f7bb))
* rule playground in the back office ([cfdf72b](https://github.com/liccioni/enterprise-archetypes/commit/cfdf72bea4e58fdcff289c9af2bad9d85d299c44))
* typed API client, exact money and errors for the back office ([4a0bcc4](https://github.com/liccioni/enterprise-archetypes/commit/4a0bcc418bb124e575d7eff3671401785f3f1f18))


### Bug Fixes

* a party name click navigates once ([7058b7d](https://github.com/liccioni/enterprise-archetypes/commit/7058b7d9d5c99f018b1f11ad983cfb7c0365501d))
* as-you-type validation, no-match state and party links ([5fc2e57](https://github.com/liccioni/enterprise-archetypes/commit/5fc2e57b5a9fd0743f3005fddc23f7e60365ba03))
* mobile burger menu and highlighted current section ([1846caf](https://github.com/liccioni/enterprise-archetypes/commit/1846cafe37d0615387f541ee44bdb6de8f99461c))
* new order VAT rate is a percentage, default 17.5 ([f124160](https://github.com/liccioni/enterprise-archetypes/commit/f1241603523997d52c43222a064ed11d84b60c88))
* no resource cache behind the client-route fallback ([9be84fa](https://github.com/liccioni/enterprise-archetypes/commit/9be84fa517b589362ad84f8c730f4938b55015c6))
* safe capabilities save, live facts validation, shared address fields ([2114c20](https://github.com/liccioni/enterprise-archetypes/commit/2114c206e94fae19e70be07f96c48acf386b3b0a))
* serve index.html uncached and hashed assets immutable ([f8a65c7](https://github.com/liccioni/enterprise-archetypes/commit/f8a65c71d19c0656d4ccf908ec8c0623c5a22257))
* show rule overrides in price rule text ([f8e42bb](https://github.com/liccioni/enterprise-archetypes/commit/f8e42bbb630e11d8f0034ca7842229c2b936a747))

## [0.4.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.3.0...v0.4.0) (2026-12-23)


### Features

* rule playground (Phase 13) ([1ebf051](https://github.com/liccioni/enterprise-archetypes/commit/1ebf051a7d7727798719b477346b8c260163b9da))

## [0.3.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.2.0...v0.3.0) (2026-12-23)


### Features

* addresses on Add a party (Phase 12) ([73a3dd3](https://github.com/liccioni/enterprise-archetypes/commit/73a3dd337c0b1ab0c8a098b5d003ba23935e59e1))

## [0.2.0](https://github.com/liccioni/enterprise-archetypes/compare/v0.1.1...v0.2.0) (2026-12-23)


### Features

* roles and responsibilities (Phase 11) ([f442aae](https://github.com/liccioni/enterprise-archetypes/commit/f442aae186e9f3bc31ff880892600b7f60ec6056))

## [0.1.1](https://github.com/liccioni/enterprise-archetypes/compare/v0.1.0...v0.1.1) (2026-12-22)


### Bug Fixes

* show which quantity a quote is for ([c94dac5](https://github.com/liccioni/enterprise-archetypes/commit/c94dac5fd241ffbc8b0f1f905f0f6508e017633d))

## 0.1.0 (2026-12-22)

The first version, as of [23005c3](https://github.com/liccioni/enterprise-archetypes/commit/23005c3b9298a443b4f5367b3932825a5cc86084),
from before releases were versioned with release-please. It was never tagged or released on its own.

### Features

* **library:** the archetype patterns of chapters 4–12 of Arlow & Neustadt's *Enterprise Patterns and MDA*, in
  plain Java 25 with no framework: Party and PartyRelationship, customer relationship management, Product
  (with packages, measured products and services), Inventory, Order (with discounts, taxes and payments),
  Quantity, Money and Rule
* **terminal story:** a plain Java program that walks Acme selling Bob twelve widgets through the library
* **Spring app:** JPA entities that map to and from the library's types, Flyway migrations, a JSON API over
  parties, products and orders, and a demo page to search parties, quote products and place and progress orders
* **end-to-end scenarios:** Cucumber journeys over the API and database
* **container image:** built with Jib for amd64 and arm64, published to GHCR and deployed to Render from `main`
