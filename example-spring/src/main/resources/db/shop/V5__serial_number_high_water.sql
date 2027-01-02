-- The highest serial number the app has given each product's stock (Phase 16). Delivered stock leaves the stock
-- table, so new stock can't be numbered from what is left there without reusing delivered serial numbers.
create table serial_number_high_water (
    product_id varchar(100) not null,
    highest    integer      not null,
    constraint pk_serial_number_high_water primary key (product_id)
);
