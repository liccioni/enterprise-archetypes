-- V1: the party tables, from the shop's old V1 (the schema the JPA entities of Phase 6 and Phase 7 need, on H2),
-- with the preferences column its old V5 added.
--
-- Generated from Hibernate's own DDL for the entities, then tidied by hand: tables grouped by archetype, parents
-- before children, columns in reading order, and every constraint named (pk_<table>, fk_<table>_<parent>,
-- uq_<table>). Hibernate runs with ddl-auto=validate, so a mismatch with the entities fails startup and the tests.
--
-- Never edit this file once it has shipped: change the schema with a new V<n>__<what>.sql beside it.

-- Party ---------------------------------------------------------------------------------------------------------

create table party (
    id          varchar(100)  not null,
    seq         bigint        not null,
    kind        enum ('ORGANIZATION','PERSON') not null,
    description varchar(2000),
    date_of_birth date,
    gender      enum ('FEMALE','MALE','NOT_KNOWN','NOT_SPECIFIED'),
    constraint pk_party primary key (id)
);

create table party_person_name (
    party_id       varchar(100)  not null,
    list_index     integer       not null check (list_index >= 0),
    prefixes       varchar(1000),
    given_name     varchar(200),
    preferred_name varchar(200),
    middle_names   varchar(1000),
    family_name    varchar(200)  not null,
    suffixes       varchar(1000),
    name_uses      varchar(1000),
    valid_from     timestamp(9) with time zone,
    valid_to       timestamp(9) with time zone,
    constraint pk_party_person_name primary key (list_index, party_id),
    constraint fk_party_person_name_party foreign key (party_id) references party (id)
);

create table party_organization_name (
    party_id   varchar(100) not null,
    list_index integer      not null check (list_index >= 0),
    name       varchar(500) not null,
    name_use   varchar(200),
    valid_from timestamp(9) with time zone,
    valid_to   timestamp(9) with time zone,
    constraint pk_party_organization_name primary key (list_index, party_id),
    constraint fk_party_organization_name_party foreign key (party_id) references party (id)
);

create table party_known_name (
    party_id varchar(100) not null,
    name     varchar(500),
    constraint uq_party_known_name unique (party_id, name),
    constraint fk_party_known_name_party foreign key (party_id) references party (id)
);

create table party_address (
    party_id                       varchar(100)  not null,
    list_index                     integer       not null check (list_index >= 0),
    kind                           enum ('EMAIL','GEOGRAPHIC','TELECOM','WEB_PAGE') not null,
    address_uses                   varchar(1000) not null,
    valid_from                     timestamp(9) with time zone,
    valid_to                       timestamp(9) with time zone,
    -- EMAIL
    email_address                  varchar(500),
    -- WEB_PAGE
    url                            varchar(2000),
    -- TELECOM
    country_code                   varchar(10),
    national_direct_dialing_prefix varchar(10),
    area_code                      varchar(20),
    number                         varchar(50),
    extension                      varchar(20),
    physical_type                  varchar(100),
    -- GEOGRAPHIC
    address_lines                  varchar(2000),
    city                           varchar(200),
    region_or_state                varchar(200),
    zip_or_post_code               varchar(50),
    country_alpha2_code            varchar(2),
    country_alpha3_code            varchar(3),
    country_numeric_code           varchar(3),
    country_short_name             varchar(200),
    country_official_name          varchar(500),
    country_description            varchar(2000),
    constraint pk_party_address primary key (list_index, party_id),
    constraint fk_party_address_party foreign key (party_id) references party (id)
);

create table party_registered_identifier (
    party_id               varchar(100) not null,
    list_index             integer      not null check (list_index >= 0),
    identifier             varchar(200) not null,
    identifier_type        varchar(100),
    registration_authority varchar(200) not null,
    valid_from             timestamp(9) with time zone,
    valid_to               timestamp(9) with time zone,
    constraint pk_party_registered_identifier primary key (list_index, party_id),
    constraint fk_party_registered_identifier_party foreign key (party_id) references party (id)
);

create table retired_party_identifier (
    id varchar(100) not null,
    constraint pk_retired_party_identifier primary key (id)
);

-- Party preferences (old V5; Phase 7y, Decision 2). A party's general preferences (§4.22) as hand-written JSON:
-- each preference's type and options, the chosen option and its weight with the whole unit. Null when the party
-- has none; customers' own preferences aren't stored, as the app stores no Customer.

alter table party add column preferences clob;
