-- The order each stock request was made for (Phase 16b), so a booked service slot can say which order booked it.
alter table order_stock_request add column order_id varchar(100);
