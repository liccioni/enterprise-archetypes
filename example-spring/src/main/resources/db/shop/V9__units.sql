-- Units the app adds to the library's built-ins, standard conversions between units, and the units a product type
-- is sold by (Phase 18b, ch 10 and §7.24). Units are kept by reference: a symbol, or a derived unit's terms.
create table unit (
    symbol varchar(32) not null,
    name varchar(64) not null,
    definition varchar(255),
    constraint pk_unit primary key (symbol),
    constraint uq_unit_name unique (name)
);

create table unit_conversion (
    id uuid not null,
    source varchar(128) not null,
    target varchar(128) not null,
    factor decimal(19, 9) not null,
    constraint pk_unit_conversion primary key (id),
    constraint uq_unit_conversion_pair unique (source, target)
);

create table product_type_measure (
    product_type_id varchar(100) not null,
    preferred_unit varchar(128) not null,
    constraint pk_product_type_measure primary key (product_type_id),
    constraint fk_product_type_measure foreign key (product_type_id) references product_type (id)
);

create table product_type_measure_unit (
    product_type_id varchar(100) not null,
    unit varchar(128) not null,
    constraint pk_product_type_measure_unit primary key (product_type_id, unit),
    constraint fk_product_type_measure_unit foreign key (product_type_id) references product_type_measure (product_type_id)
);
