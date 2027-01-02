-- V7: Responsibilities and Capabilities (Phase 11, §5.8–5.9): the responsibilities a role type defines, what each
-- party is recorded as capable of, and the responsibilities given to each role. Rule sets, contexts and signatures
-- are stored as JSON, as V2's requirements are.

create table party_role_type_responsibility (
    role_type_name varchar(200)  not null,
    name           varchar(200)  not null,
    description    varchar(2000),
    mandatory      boolean       not null,
    conditions     clob,
    requirements   clob,
    constraint uq_party_role_type_responsibility unique (role_type_name, name),
    constraint fk_party_role_type_responsibility_party_role_type foreign key (role_type_name)
        references party_role_type (name)
);

-- No foreign key to party, as party_role has none.
create table party_capabilities (
    party_id varchar(100) not null,
    facts    clob         not null,
    constraint pk_party_capabilities primary key (party_id)
);

-- The responsibility itself is read back from the role's type by name.
create table assigned_responsibility (
    seq         bigint       not null,
    role_id     varchar(100) not null,
    name        varchar(200) not null,
    mandatory   boolean      not null,
    valid_from  timestamp(9) with time zone,
    valid_to    timestamp(9) with time zone,
    assigned_by clob,
    constraint pk_assigned_responsibility primary key (seq),
    constraint uq_assigned_responsibility unique (role_id, name),
    constraint fk_assigned_responsibility_party_role foreign key (role_id) references party_role (id)
);
