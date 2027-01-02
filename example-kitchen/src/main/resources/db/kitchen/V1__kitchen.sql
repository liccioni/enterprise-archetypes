-- V1: the kitchen's tables (Phase 19b): sites, their checklists and checks, the runs recorded against a checklist on a
-- business date with each check's result, and the alerts raised when a window is missed or a check fails.
--
-- Keys are UUID strings. Parties (the business, the site, whoever records, signs off or resolves) are the shared
-- module's; the kitchen references the shared party table and never a shop table. Constraints are named as the
-- shared tables' are (pk_<table>, fk_<table>_<column>, uq_<table>). Hibernate runs with ddl-auto=validate.
--
-- Never edit this file once it has shipped: change the schema with a new V<n>__<what>.sql beside it.

create table kitchen_site (
    id                varchar(36)  not null,
    party_id          varchar(100) not null,
    business_party_id varchar(100) not null,
    time_zone         varchar(100) not null,
    constraint pk_kitchen_site primary key (id),
    constraint fk_kitchen_site_party foreign key (party_id) references party (id),
    constraint fk_kitchen_site_business_party foreign key (business_party_id) references party (id),
    constraint uq_kitchen_site unique (party_id)
);

create table kitchen_checklist (
    id           varchar(36)  not null,
    site_id      varchar(36)  not null,
    name         varchar(200) not null,
    window_start time         not null,
    window_end   time         not null,
    role_type    varchar(200) not null,
    created_on   date         not null,
    constraint pk_kitchen_checklist primary key (id),
    constraint fk_kitchen_checklist_site foreign key (site_id) references kitchen_site (id),
    constraint uq_kitchen_checklist unique (site_id, name)
);

create table kitchen_check (
    id             varchar(36)  not null,
    checklist_id   varchar(36)  not null,
    position       integer      not null,
    label          varchar(500) not null,
    responsibility varchar(200) not null,
    constraint pk_kitchen_check primary key (id),
    constraint fk_kitchen_check_checklist foreign key (checklist_id) references kitchen_checklist (id),
    constraint uq_kitchen_check unique (checklist_id, position)
);

create table kitchen_run (
    id            varchar(36)                 not null,
    checklist_id  varchar(36)                 not null,
    business_date date                        not null,
    recorded_by   varchar(100)                not null,
    recorded_at   timestamp(9) with time zone not null,
    readings      clob                        not null,
    signed_off_by varchar(100),
    signed_off_at timestamp(9) with time zone,
    constraint pk_kitchen_run primary key (id),
    constraint fk_kitchen_run_checklist foreign key (checklist_id) references kitchen_checklist (id),
    constraint fk_kitchen_run_recorded_by foreign key (recorded_by) references party (id),
    constraint fk_kitchen_run_signed_off_by foreign key (signed_off_by) references party (id),
    constraint uq_kitchen_run unique (checklist_id, business_date)
);

create table kitchen_check_result (
    id          varchar(36) not null,
    run_id      varchar(36) not null,
    check_id    varchar(36) not null,
    passed      boolean     not null,
    explanation clob        not null,
    constraint pk_kitchen_check_result primary key (id),
    constraint fk_kitchen_check_result_run foreign key (run_id) references kitchen_run (id),
    constraint fk_kitchen_check_result_check foreign key (check_id) references kitchen_check (id),
    constraint uq_kitchen_check_result unique (run_id, check_id)
);

create table kitchen_alert (
    id            varchar(36)                 not null,
    site_id       varchar(36)                 not null,
    kind          varchar(20)                 not null,
    checklist_id  varchar(36)                 not null,
    business_date date                        not null,
    run_id        varchar(36),
    raised_at     timestamp(9) with time zone not null,
    resolved_at   timestamp(9) with time zone,
    resolved_by   varchar(100),
    note          varchar(2000),
    constraint pk_kitchen_alert primary key (id),
    constraint fk_kitchen_alert_site foreign key (site_id) references kitchen_site (id),
    constraint fk_kitchen_alert_checklist foreign key (checklist_id) references kitchen_checklist (id),
    constraint fk_kitchen_alert_run foreign key (run_id) references kitchen_run (id),
    constraint fk_kitchen_alert_resolved_by foreign key (resolved_by) references party (id),
    constraint uq_kitchen_alert unique (checklist_id, business_date, kind)
);
