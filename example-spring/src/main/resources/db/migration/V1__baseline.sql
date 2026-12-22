-- V1: the schema the JPA entities of Phase 6 and Phase 7 need, on H2.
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

-- Product -------------------------------------------------------------------------------------------------------

create table product_type (
    id          varchar(100)  not null,
    seq         bigint        not null,
    name        varchar(500)  not null,
    description varchar(2000),
    constraint pk_product_type primary key (id)
);

create table product_type_mandatory_feature (
    product_type_id varchar(100)  not null,
    list_index      integer       not null check (list_index >= 0),
    name            varchar(200)  not null,
    description     varchar(2000),
    possible_values varchar(4000) not null,
    constraint pk_product_type_mandatory_feature primary key (list_index, product_type_id),
    constraint fk_product_type_mandatory_feature_product_type foreign key (product_type_id) references product_type (id)
);

create table product_type_optional_feature (
    product_type_id varchar(100)  not null,
    list_index      integer       not null check (list_index >= 0),
    name            varchar(200)  not null,
    description     varchar(2000),
    possible_values varchar(4000) not null,
    constraint pk_product_type_optional_feature primary key (list_index, product_type_id),
    constraint fk_product_type_optional_feature_product_type foreign key (product_type_id) references product_type (id)
);

create table product_type_price (
    product_type_id varchar(100)   not null,
    list_index      integer        not null check (list_index >= 0),
    amount          numeric(38,16) not null,
    currency_code   varchar(3)     not null,
    valid_from      timestamp(9) with time zone,
    valid_to        timestamp(9) with time zone,
    preconditions   clob,
    constraint pk_product_type_price primary key (list_index, product_type_id),
    constraint fk_product_type_price_product_type foreign key (product_type_id) references product_type (id)
);

create table catalog_entry (
    catalog_identifier varchar(200)  not null,
    seq                bigint        not null,
    description        varchar(2000),
    constraint pk_catalog_entry primary key (catalog_identifier)
);

create table catalog_entry_category (
    catalog_identifier varchar(200) not null,
    category           varchar(200),
    constraint uq_catalog_entry_category unique (catalog_identifier, category),
    constraint fk_catalog_entry_category_catalog_entry foreign key (catalog_identifier) references catalog_entry (catalog_identifier)
);

create table catalog_entry_product (
    catalog_identifier varchar(200) not null,
    list_index         integer      not null check (list_index >= 0),
    product_type_id    varchar(100),
    constraint pk_catalog_entry_product primary key (list_index, catalog_identifier),
    constraint fk_catalog_entry_product_catalog_entry foreign key (catalog_identifier) references catalog_entry (catalog_identifier)
);

-- Order ---------------------------------------------------------------------------------------------------------

create table orders (
    id                                varchar(100)  not null,
    seq                               bigint        not null,
    kind                              enum ('PURCHASE','SALES') not null,
    date_created                      timestamp(9) with time zone not null,
    date_sent                         timestamp(9) with time zone,
    date_purchase_order_received      timestamp(9) with time zone,
    customer_purchase_order_reference varchar(200),
    sales_channel                     varchar(200),
    terms_and_conditions              clob,
    receiver_party_identifier         varchar(100),
    receiver_role_identifier          varchar(100),
    receiver_name                     varchar(500),
    receiver_address                  varchar(2000),
    receiver_telephone_number         varchar(50),
    receiver_email_address            varchar(500),
    receiver_delivery_instructions    varchar(2000),
    events                            clob          not null,
    constraint pk_orders primary key (id)
);

create table order_party (
    order_id         varchar(100)  not null,
    role             enum ('ORDER_INITIATOR','ORDER_LINE_RECEIVER','ORDER_RECEIVER','PAYMENT_RECEIVER','PURCHASER',
                           'SALES_AGENT','VENDOR') not null,
    party_identifier varchar(100),
    role_identifier  varchar(100),
    name             varchar(500)  not null,
    address          varchar(2000) not null,
    telephone_number varchar(50),
    email_address    varchar(500),
    constraint pk_order_party primary key (order_id, role),
    constraint fk_order_party_orders foreign key (order_id) references orders (id)
);

create table order_charge (
    order_id        varchar(100)   not null,
    list_index      integer        not null check (list_index >= 0),
    line_identifier varchar(100)   not null,
    description     varchar(2000)  not null,
    amount          numeric(38,16) not null,
    currency_code   varchar(3)     not null,
    taxes           varchar(4000)  not null,
    charge_comment  varchar(2000),
    constraint pk_order_charge primary key (list_index, order_id),
    constraint fk_order_charge_orders foreign key (order_id) references orders (id)
);

create sequence order_line_seq start with 1 increment by 50;

create table order_line (
    pk                             bigint         not null,
    order_id                       varchar(100)   not null,
    list_index                     integer        check (list_index >= 0),
    line_identifier                varchar(100)   not null,
    product_type                   varchar(100)   not null,
    serial_number                  varchar(100),
    description                    varchar(2000)  not null,
    number_ordered                 integer        not null,
    unit_price                     numeric(38,16) not null,
    currency_code                  varchar(3)     not null,
    taxes                          varchar(4000)  not null,
    expected_delivery_date         timestamp(9) with time zone,
    line_comment                   varchar(2000),
    receiver_party_identifier      varchar(100),
    receiver_role_identifier       varchar(100),
    receiver_name                  varchar(500),
    receiver_address               varchar(2000),
    receiver_telephone_number      varchar(50),
    receiver_email_address         varchar(500),
    receiver_delivery_instructions varchar(2000),
    constraint pk_order_line primary key (pk),
    constraint fk_order_line_orders foreign key (order_id) references orders (id)
);

create table order_line_charge (
    order_line_pk   bigint         not null,
    list_index      integer        not null check (list_index >= 0),
    line_identifier varchar(100)   not null,
    description     varchar(2000)  not null,
    amount          numeric(38,16) not null,
    currency_code   varchar(3)     not null,
    taxes           varchar(4000)  not null,
    charge_comment  varchar(2000),
    constraint pk_order_line_charge primary key (list_index, order_line_pk),
    constraint fk_order_line_charge_order_line foreign key (order_line_pk) references order_line (pk)
);
