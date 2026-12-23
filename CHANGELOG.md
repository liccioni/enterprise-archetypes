# Changelog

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
