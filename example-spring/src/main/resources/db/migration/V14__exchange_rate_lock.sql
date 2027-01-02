-- One row that adding an exchange rate locks first (select ... for update), so rate writes take turns: the overlap
-- check and the insert after it can't interleave with another request's (issue #117). Reads don't take the lock.
create table exchange_rate_lock (
    id int not null,
    constraint pk_exchange_rate_lock primary key (id)
);

insert into exchange_rate_lock (id) values (1);
