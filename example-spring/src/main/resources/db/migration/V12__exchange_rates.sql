-- Exchange rate types and exchange rates (Phase 18a, §11.8), kept by JpaCurrencyConverter. A rate's type is null for
-- an untyped rate; the library allows one rate per pair and type at any instant, which the converter checks.
create table exchange_rate_type (
    identifier varchar(64) not null,
    description varchar(255),
    valid_from timestamp,
    valid_to timestamp,
    constraint pk_exchange_rate_type primary key (identifier)
);

create table exchange_rate (
    id uuid not null,
    from_currency varchar(3) not null,
    to_currency varchar(3) not null,
    rate decimal(19, 9) not null,
    valid_from timestamp,
    valid_to timestamp,
    rate_type varchar(64),
    constraint pk_exchange_rate primary key (id),
    constraint fk_exchange_rate_type foreign key (rate_type) references exchange_rate_type (identifier)
);

create index ix_exchange_rate_pair on exchange_rate (from_currency, to_currency);
