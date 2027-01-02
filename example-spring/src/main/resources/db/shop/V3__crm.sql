-- V4: CRM (Phase 7v part 2): one row per customer service case, the whole case (threads, communications, actions,
-- outcomes) as hand-written JSON in a clob, plus every communication identifier ever used, which are unique across
-- all cases. Constraints are named as V1's are.
--
-- raised_by is a party role identifier with no foreign key to party_role, as the in-memory manager keeps a case
-- whatever becomes of its roles.

create table customer_service_case (
    id           varchar(100) not null,
    seq          bigint       not null,
    raised_by    varchar(100) not null,
    service_case clob         not null,
    constraint pk_customer_service_case primary key (id),
    constraint uq_customer_service_case unique (seq)
);

create index ix_customer_service_case_raised_by on customer_service_case (raised_by, seq);

create table used_communication_identifier (
    id varchar(100) not null,
    constraint pk_used_communication_identifier primary key (id)
);
