-- V6: Services in the inventory (§8.6–8.7). A service entry is an inventory_entry row with a service_type; a
-- delivery in stock is an inventory_stock row with a service_instance. Service types and deliveries are hand-written
-- JSON in clob columns, as V3's values are. Constraints are named as V1's are.
--
-- A capacity manager is behaviour, not data: the entry keeps the bean name of one of the app's CapacityManager beans.
-- A delivery's product instance stays in inventory_stock.instance; service_instance holds the rest of the delivery:
-- its service type, status, and scheduled and actual times.

alter table inventory_entry add column service_type clob;

alter table inventory_entry add column capacity_manager varchar(100);

-- only a service entry has a capacity manager
alter table inventory_entry add constraint ck_inventory_entry_capacity_manager
    check (capacity_manager is null or service_type is not null);

alter table inventory_stock add column service_instance clob;
