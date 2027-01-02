-- The shop's role and relationship types (issue #185): reference data, seeded here rather than defined in code, so
-- they are in place before the app serves a request. The shop looks each one up by name.
--
-- Rule sets are the JSON RuleSetJson.toJson writes; SeededTypesTest reads every type back through the manager and
-- compares it with its definition, so an edit here that changes a type fails the build.
--
-- Never edit this file once it has shipped: change the types with a new V<n>__<what>.sql beside it.

-- Employment (§5.8-5.9): an organization employs a person.
insert into party_role_type (name, description, requirements) values
    ('Employer', 'employs people', null),
    ('Employee', 'works for an employer',
     '{"name":"adult","rules":[{"name":"adult","terms":[{"type":"variable","name":"age"},{"type":"number","value":"18"},{"type":"operator","operator":"GREATER_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}');

insert into party_role_type_constraint (role_type_name, type_of_party) values
    ('Employer', 'ORGANIZATION'),
    ('Employee', 'PERSON');

insert into party_role_type_responsibility (role_type_name, name, description, mandatory, conditions, requirements)
values
    ('Employee', 'Keep timesheets', 'fill in the week''s timesheet by Friday', true,
     '{"name":"on time","rules":[{"name":"on time","terms":[{"type":"variable","name":"timesheetsLate"},{"type":"number","value":"0"},{"type":"operator","operator":"EQUAL_TO"}]}],"ruleOverrides":[]}',
     null),
    ('Employee', 'Review juniors', 'review each junior''s work twice a year', false,
     '{"name":"enough reviews","rules":[{"name":"enough reviews","terms":[{"type":"variable","name":"reviewsDone"},{"type":"number","value":"4"},{"type":"operator","operator":"GREATER_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}',
     '{"name":"senior","rules":[{"name":"senior","terms":[{"type":"variable","name":"seniority"},{"type":"number","value":"3"},{"type":"operator","operator":"GREATER_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}');

insert into party_relationship_type (name, description, requirements) values
    ('Employment', 'a person works for an organization', null);

insert into party_relationship_type_constraint
    (relationship_type_name, list_index, client_role_type_name, supplier_role_type_name) values
    ('Employment', 0, 'Employer', 'Employee');

-- Customer service (§6.3, §6.6): the CRM archetype recognises these by name (CrmRoleTypes).
insert into party_role_type (name, description, requirements) values
    ('Customer', 'buys, or may buy, goods or services', null),
    ('Customer agent', 'acts on behalf of a customer', null),
    ('Customer service representative', 'deals with customers for the business', null);

insert into party_role_type_constraint (role_type_name, type_of_party) values
    ('Customer', 'PERSON'),
    ('Customer', 'ORGANIZATION'),
    ('Customer agent', 'PERSON'),
    ('Customer agent', 'ORGANIZATION'),
    ('Customer service representative', 'PERSON');
