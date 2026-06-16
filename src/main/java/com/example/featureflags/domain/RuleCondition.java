package com.example.featureflags.domain;

import java.util.List;

/**
 * Immutable condition: matches when {@code operator} relates the context's value
 * for {@code attribute} to one of the {@code values}.
 */
public record RuleCondition(
        ContextAttribute attribute,
        ConditionOperator operator,
        List<String> values
) {
    public RuleCondition {
        values = values == null ? List.of() : List.copyOf(values);
    }

    public boolean matches(EvaluationContext context) {
        return operator.matches(context.valueOf(attribute), values);
    }
}
