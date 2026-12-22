-- V2: PartyRelationship (Phase 7v): role and relationship types keyed by name, the roles parties play, and the
-- relationships between roles. Constraints are named as V1's are (pk_<table>, fk_<table>_<parent>, uq_<table>).
--
-- A role has no foreign key to party: it outlives its party's deletion, as in the in-memory manager.

create table party_role_type (
    name         varchar(200)  not null,
    description  varchar(2000),
    requirements clob,
    constraint pk_party_role_type primary key (name)
);

create table party_role_type_constraint (
    role_type_name varchar(200) not null,
    type_of_party  enum ('ORGANIZATION','PERSON'),
    constraint uq_party_role_type_constraint unique (role_type_name, type_of_party),
    constraint fk_party_role_type_constraint_party_role_type foreign key (role_type_name)
        references party_role_type (name)
);

create table party_relationship_type (
    name         varchar(200)  not null,
    description  varchar(2000),
    requirements clob,
    constraint pk_party_relationship_type primary key (name)
);

create table party_relationship_type_constraint (
    relationship_type_name  varchar(200) not null,
    list_index              integer      not null check (list_index >= 0),
    client_role_type_name   varchar(200) not null,
    supplier_role_type_name varchar(200) not null,
    constraint pk_party_relationship_type_constraint primary key (list_index, relationship_type_name),
    constraint fk_party_relationship_type_constraint_party_relationship_type foreign key (relationship_type_name)
        references party_relationship_type (name)
);

create table party_role (
    id             varchar(100) not null,
    seq            bigint       not null,
    party_id       varchar(100) not null,
    role_type_name varchar(200) not null,
    constraint pk_party_role primary key (id),
    constraint fk_party_role_party_role_type foreign key (role_type_name) references party_role_type (name)
);

-- rolesOf looks roles up by party.
create index ix_party_role_party_id on party_role (party_id);

create table party_relationship (
    seq                    bigint       not null,
    client_role_id         varchar(100) not null,
    supplier_role_id       varchar(100) not null,
    relationship_type_name varchar(200) not null,
    constraint pk_party_relationship primary key (seq),
    constraint uq_party_relationship unique (client_role_id, supplier_role_id, relationship_type_name),
    constraint fk_party_relationship_client_role foreign key (client_role_id) references party_role (id),
    constraint fk_party_relationship_supplier_role foreign key (supplier_role_id) references party_role (id),
    constraint fk_party_relationship_party_relationship_type foreign key (relationship_type_name)
        references party_relationship_type (name)
);
