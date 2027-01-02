-- V3: Inventory (Phase 7v): one row per entry, per instance in stock, and per waiting request or current
-- reservation, plus every reservation request identifier ever accepted. Product types, instances, policies, party
-- summaries and rule contexts are hand-written JSON in clob columns. Constraints are named as V1's are.
--
-- An instance's reserved_by is the one record of what is reserved; it refers to the reservation's request row.
-- reservation_request comes first so inventory_stock can refer to it.

create table inventory_entry (
    product_id          varchar(100) not null,
    seq                 bigint       not null,
    product_type        clob         not null,
    availability_policy clob,
    cancellation_policy clob,
    -- restock_rules and restock_context are both set or both null
    restock_rules       clob,
    restock_context     clob,
    constraint pk_inventory_entry primary key (product_id)
);

create table inventory_entry_purchase_order (
    product_id varchar(100) not null,
    list_index integer      not null check (list_index >= 0),
    order_id   varchar(100) not null,
    constraint pk_inventory_entry_purchase_order primary key (list_index, product_id),
    constraint uq_inventory_entry_purchase_order unique (product_id, order_id),
    constraint fk_inventory_entry_purchase_order_inventory_entry foreign key (product_id)
        references inventory_entry (product_id)
);

create table reservation_request (
    id                  varchar(100) not null,
    seq                 bigint       not null,
    product_id          varchar(100) not null,
    date_received       timestamp(9) with time zone not null,
    number_requested    integer      not null check (number_requested >= 1),
    requester           clob         not null,
    receivers           clob         not null,
    context             clob,
    status              enum ('RESERVED','WAITING') not null,
    -- set once reserved
    date_actioned       timestamp(9) with time zone,
    reserved_seq        bigint,
    cancellation_policy clob,
    constraint pk_reservation_request primary key (id),
    constraint fk_reservation_request_inventory_entry foreign key (product_id) references inventory_entry (product_id)
);

create table inventory_stock (
    serial_number varchar(100) not null,
    product_id    varchar(100) not null,
    seq           bigint       not null,
    arrived       timestamp(9) with time zone not null,
    instance      clob         not null,
    reserved_by   varchar(100),
    constraint pk_inventory_stock primary key (serial_number),
    constraint fk_inventory_stock_inventory_entry foreign key (product_id) references inventory_entry (product_id),
    constraint fk_inventory_stock_reservation_request foreign key (reserved_by) references reservation_request (id)
);

create table used_reservation_identifier (
    id varchar(100) not null,
    constraint pk_used_reservation_identifier primary key (id)
);
