package com.example.featureflags.domain;

import com.example.featureflags.entity.ConditionEntity;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.entity.RuleEntity;
import java.io.Serializable;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Immutable, fully-resolved snapshot of a flag used for evaluation and caching.
 * Decoupled from JPA so cached values never hold lazy proxies or open sessions.
 */
public record FlagDefinition(
        String name,
        boolean enabled,
        FlagState defaultState,
        List<EvaluationRule> rules
) implements Serializable {

    public FlagDefinition {
        // Canonicalise: rules are always evaluated in ascending priority order,
        // regardless of the order they were supplied in.
        rules = rules == null ? List.of() : rules.stream()
                .sorted(Comparator.comparingInt(EvaluationRule::priority))
                .collect(Collectors.toUnmodifiableList());
    }

    public static FlagDefinition from(FlagEntity entity) {
        List<EvaluationRule> rules = entity.getRules().stream()
                .sorted(Comparator.comparingInt(RuleEntity::getPriority))
                .map(FlagDefinition::toRule)
                .toList();
        return new FlagDefinition(entity.getName(), entity.isEnabled(), entity.getDefaultState(), rules);
    }

    private static EvaluationRule toRule(RuleEntity rule) {
        List<RuleCondition> conditions = rule.getConditions().stream()
                .map(FlagDefinition::toCondition)
                .toList();
        return new EvaluationRule(
                rule.getPriority(),
                rule.getDescription(),
                rule.getState(),
                rule.getRolloutPercentage(),
                conditions);
    }

    private static RuleCondition toCondition(ConditionEntity condition) {
        return new RuleCondition(
                condition.getAttribute(),
                condition.getOperator(),
                List.copyOf(condition.getValues()));
    }
}
