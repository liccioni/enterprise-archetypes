-- V8: rule sets saved from the demo page's rule playground (Phase 13, ch 12), as JSON in RuleSetJson's form, with two
-- examples to open.

create table saved_rule_set (
    id       varchar(36)                 not null,
    name     varchar(200)                not null,
    rule_set clob                        not null,
    saved_at timestamp(9) with time zone not null,
    constraint pk_saved_rule_set primary key (id),
    constraint uq_saved_rule_set_name unique (name)
);

insert into saved_rule_set (id, name, rule_set, saved_at) values
('6f1d2c3a-0001-4000-8000-000000000001', 'volume discount',
 '{"name":"volume discount","rules":[{"name":"tenOrMore","terms":[{"type":"variable","name":"quantityOrdered"},{"type":"number","value":"10"},{"type":"operator","operator":"GREATER_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}',
 timestamp with time zone '2026-12-23 00:00:00+00:00'),
('6f1d2c3a-0002-4000-8000-000000000002', 'weekday member',
 '{"name":"weekday member","rules":[{"name":"member","terms":[{"type":"proposition","name":"isMember"},{"type":"proposition","name":"isWeekend"},{"type":"operator","operator":"NOT"},{"type":"operator","operator":"AND"}]},{"name":"early","terms":[{"type":"variable","name":"orderDate"},{"type":"date","value":"2027-01-01T00:00:00Z"},{"type":"operator","operator":"LESS_THAN"}]}],"ruleOverrides":[]}',
 timestamp with time zone '2026-12-23 00:00:00+00:00');
