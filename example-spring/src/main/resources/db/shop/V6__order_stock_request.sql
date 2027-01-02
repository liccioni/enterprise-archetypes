-- The reservation requests the app made for its sales orders (Phase 16), so it can tell an order that asked for stock
-- from one opened before its product was tracked without reading the inventory's own tables.
create table order_stock_request (
    reservation_id varchar(100) not null,
    constraint pk_order_stock_request primary key (reservation_id)
);
