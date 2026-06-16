package com.example.featureflags.support;

import com.example.featureflags.domain.ConditionOperator;
import com.example.featureflags.domain.ContextAttribute;
import com.example.featureflags.domain.EvaluationRule;
import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.domain.RuleCondition;
import java.util.List;

/**
 * Tiny test fixtures/builders for assembling {@link FlagDefinition}s concisely.
 */
public final class Flags {

    private Flags() {
    }

    public static FlagDefinition flag(String name, FlagState defaultState, EvaluationRule... rules) {
        return new FlagDefinition(name, true, defaultState, List.of(rules));
    }

    public static FlagDefinition disabled(String name, FlagState defaultState, EvaluationRule... rules) {
        return new FlagDefinition(name, false, defaultState, List.of(rules));
    }

    public static EvaluationRule rule(int priority, FlagState state, RuleCondition... conditions) {
        return new EvaluationRule(priority, "rule-" + priority, state, null, List.of(conditions));
    }

    public static EvaluationRule rolloutRule(int priority, FlagState state, int percentage,
                                             RuleCondition... conditions) {
        return new EvaluationRule(priority, "rollout-" + priority, state, percentage, List.of(conditions));
    }

    public static RuleCondition tierIn(String... tiers) {
        return new RuleCondition(ContextAttribute.SUBSCRIPTION_TIER, ConditionOperator.IN, List.of(tiers));
    }

    public static RuleCondition regionEquals(String region) {
        return new RuleCondition(ContextAttribute.REGION, ConditionOperator.EQUALS, List.of(region));
    }

    public static RuleCondition regionNotIn(String... regions) {
        return new RuleCondition(ContextAttribute.REGION, ConditionOperator.NOT_IN, List.of(regions));
    }
}
