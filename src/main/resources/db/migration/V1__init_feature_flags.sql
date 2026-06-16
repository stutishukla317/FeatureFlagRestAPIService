-- Feature flag core schema.

CREATE TABLE flags (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(200) NOT NULL UNIQUE,
    description   VARCHAR(1000),
    default_state VARCHAR(8)   NOT NULL DEFAULT 'OFF',
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_flags_default_state CHECK (default_state IN ('ON', 'OFF'))
);

CREATE TABLE rules (
    id                 UUID        PRIMARY KEY,
    flag_id            UUID        NOT NULL REFERENCES flags (id) ON DELETE CASCADE,
    priority           INTEGER     NOT NULL,
    description        VARCHAR(1000),
    state              VARCHAR(8)  NOT NULL DEFAULT 'ON',
    rollout_percentage INTEGER,
    CONSTRAINT chk_rules_state CHECK (state IN ('ON', 'OFF')),
    CONSTRAINT chk_rules_rollout CHECK (rollout_percentage IS NULL
        OR (rollout_percentage BETWEEN 0 AND 100))
);

CREATE INDEX idx_rules_flag_id ON rules (flag_id);
CREATE INDEX idx_rules_flag_priority ON rules (flag_id, priority);

CREATE TABLE rule_conditions (
    id        UUID        PRIMARY KEY,
    rule_id   UUID        NOT NULL REFERENCES rules (id) ON DELETE CASCADE,
    attribute VARCHAR(64) NOT NULL,
    operator  VARCHAR(32) NOT NULL,
    CONSTRAINT chk_conditions_attribute CHECK (attribute IN ('USER_ID', 'SUBSCRIPTION_TIER', 'REGION')),
    CONSTRAINT chk_conditions_operator CHECK (operator IN ('EQUALS', 'NOT_EQUALS', 'IN', 'NOT_IN'))
);

CREATE INDEX idx_rule_conditions_rule_id ON rule_conditions (rule_id);

CREATE TABLE rule_condition_values (
    condition_id    UUID         NOT NULL REFERENCES rule_conditions (id) ON DELETE CASCADE,
    condition_value VARCHAR(512) NOT NULL
);

CREATE INDEX idx_rule_condition_values_condition_id ON rule_condition_values (condition_id);
