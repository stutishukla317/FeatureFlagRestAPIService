package com.example.featureflags.support;

import com.example.featureflags.domain.FlagState;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.entity.RuleEntity;

/**
 * Builders for JPA entities in tests (without persisting).
 */
public final class Entities {

    private Entities() {
    }

    public static FlagEntity flagEntity(String name, FlagState defaultState, boolean enabled) {
        FlagEntity entity = new FlagEntity();
        entity.setName(name);
        entity.setDefaultState(defaultState);
        entity.setEnabled(enabled);
        return entity;
    }

    public static RuleEntity ruleEntity(int priority, FlagState state, Integer rollout) {
        RuleEntity rule = new RuleEntity();
        rule.setPriority(priority);
        rule.setState(state);
        rule.setRolloutPercentage(rollout);
        return rule;
    }
}
