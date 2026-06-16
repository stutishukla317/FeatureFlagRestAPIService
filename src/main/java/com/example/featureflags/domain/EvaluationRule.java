package com.example.featureflags.domain;

import java.util.List;

/**
 * Immutable rule snapshot. A rule matches when all of its conditions match the
 * context and, if a rollout percentage is configured, the user falls inside it.
 */
public record EvaluationRule(
        int priority,
        String description,
        FlagState state,
        Integer rolloutPercentage,
        List<RuleCondition> conditions
) {
    public EvaluationRule {
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
    }

    public boolean hasRollout() {
        return rolloutPercentage != null;
    }

    /**
     * @return true when every condition matches the supplied context. Rollout is
     *         evaluated separately by the engine because it needs the hasher.
     */
    public boolean conditionsMatch(EvaluationContext context) {
        return conditions.stream().allMatch(c -> c.matches(context));
    }
}
