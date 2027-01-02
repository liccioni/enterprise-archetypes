-- V2: the kitchen's role and relationship types (issue #185): reference data, seeded here rather than defined in
-- code, so every kitchen app has them before it serves a request. The kitchen looks each one up by name, and this
-- history never touches a shop table or type.
--
-- Rule sets are the JSON RuleSetJson.toJson writes; SeededTypesTest reads every type back through the manager and
-- compares it with its definition, so an edit here that changes a type fails the build.
--
-- Never edit this file once it has shipped: change the types with a new V<n>__<what>.sql beside it.

-- Who the kitchen is (Call 1): a business runs sites, and people are employed at a site.
insert into party_role_type (name, description, requirements) values
    ('Kitchen business', 'runs kitchen sites', null),
    ('Kitchen site', 'a kitchen whose staff run checklists', null),
    ('Kitchen staff', 'works in a kitchen', null);

insert into party_role_type_constraint (role_type_name, type_of_party) values
    ('Kitchen business', 'ORGANIZATION'),
    ('Kitchen site', 'ORGANIZATION'),
    ('Kitchen staff', 'PERSON');

insert into party_relationship_type (name, description, requirements) values
    ('Site of', 'a business runs a kitchen site', null),
    ('Works at', 'a person is employed at a kitchen site', null);

insert into party_relationship_type_constraint
    (relationship_type_name, list_index, client_role_type_name, supplier_role_type_name) values
    ('Site of', 0, 'Kitchen business', 'Kitchen site'),
    ('Works at', 0, 'Kitchen site', 'Kitchen staff');

-- The kitchen's people (Call 2): sign-off reads the manager's optional responsibility, and each chef's mandatory
-- responsibilities are the checks a checklist can hold.
insert into party_role_type (name, description, requirements) values
    ('Kitchen manager', 'runs the kitchen and signs off its logs', null),
    ('Opening chef', 'opens the kitchen and runs the opening checks', null),
    ('Closing chef', 'closes the kitchen and runs the closing checks', null);

insert into party_role_type_constraint (role_type_name, type_of_party) values
    ('Kitchen manager', 'PERSON'),
    ('Opening chef', 'PERSON'),
    ('Closing chef', 'PERSON');

insert into party_role_type_responsibility (role_type_name, name, description, mandatory, conditions, requirements)
values
    ('Kitchen manager', 'Sign off food-safety log', 'reviews and signs a run', false, null,
     '{"name":"food safety trained","rules":[{"name":"food safety trained","terms":[{"type":"variable","name":"foodSafetyLevel"},{"type":"number","value":"2"},{"type":"operator","operator":"GREATER_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}'),
    ('Opening chef', 'Check fridge', 'the fridge is at or below 5C', true,
     '{"name":"fridge cold","rules":[{"name":"fridge cold","terms":[{"type":"variable","name":"fridgeTemp"},{"type":"number","value":"5"},{"type":"operator","operator":"LESS_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}',
     null),
    ('Opening chef', 'Check freezer', 'the freezer is at or below -18C', true,
     '{"name":"freezer cold","rules":[{"name":"freezer cold","terms":[{"type":"variable","name":"freezerTemp"},{"type":"number","value":"-18"},{"type":"operator","operator":"LESS_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}',
     null),
    ('Opening chef', 'Check hand wash', 'the hand-wash station is stocked', true,
     '{"name":"hand wash stocked","rules":[{"name":"hand wash stocked","terms":[{"type":"proposition","name":"handWashStocked"}]}],"ruleOverrides":[]}',
     null),
    ('Closing chef', 'Check bins', 'the bins are emptied', true,
     '{"name":"bins emptied","rules":[{"name":"bins emptied","terms":[{"type":"proposition","name":"binsEmptied"}]}],"ruleOverrides":[]}',
     null),
    ('Closing chef', 'Check fridge', 'the fridge is at or below 5C', true,
     '{"name":"fridge cold","rules":[{"name":"fridge cold","terms":[{"type":"variable","name":"fridgeTemp"},{"type":"number","value":"5"},{"type":"operator","operator":"LESS_THAN_OR_EQUAL_TO"}]}],"ruleOverrides":[]}',
     null),
    ('Closing chef', 'Check surfaces', 'the work surfaces are sanitised', true,
     '{"name":"surfaces sanitised","rules":[{"name":"surfaces sanitised","terms":[{"type":"proposition","name":"surfacesSanitised"}]}],"ruleOverrides":[]}',
     null);
