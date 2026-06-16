-- Seed an example flag: "new-checkout".
-- Default OFF, but:
--   priority 10: ON for all PREMIUM/ENTERPRISE users
--   priority 20: ON for 25% of users in the EU region (deterministic rollout)

INSERT INTO flags (id, name, description, default_state, enabled, version, created_at, updated_at)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'new-checkout',
    'Gradual rollout of the redesigned checkout flow',
    'OFF',
    TRUE,
    0,
    now(),
    now()
);

INSERT INTO rules (id, flag_id, priority, description, state, rollout_percentage)
VALUES (
    '22222222-2222-2222-2222-222222222222',
    '11111111-1111-1111-1111-111111111111',
    10,
    'Always on for paying customers',
    'ON',
    NULL
);

INSERT INTO rule_conditions (id, rule_id, attribute, operator)
VALUES (
    '33333333-3333-3333-3333-333333333333',
    '22222222-2222-2222-2222-222222222222',
    'SUBSCRIPTION_TIER',
    'IN'
);

INSERT INTO rule_condition_values (condition_id, condition_value)
VALUES
    ('33333333-3333-3333-3333-333333333333', 'PREMIUM'),
    ('33333333-3333-3333-3333-333333333333', 'ENTERPRISE');

INSERT INTO rules (id, flag_id, priority, description, state, rollout_percentage)
VALUES (
    '44444444-4444-4444-4444-444444444444',
    '11111111-1111-1111-1111-111111111111',
    20,
    '25% rollout to EU users',
    'ON',
    25
);

INSERT INTO rule_conditions (id, rule_id, attribute, operator)
VALUES (
    '55555555-5555-5555-5555-555555555555',
    '44444444-4444-4444-4444-444444444444',
    'REGION',
    'EQUALS'
);

INSERT INTO rule_condition_values (condition_id, condition_value)
VALUES ('55555555-5555-5555-5555-555555555555', 'EU');
