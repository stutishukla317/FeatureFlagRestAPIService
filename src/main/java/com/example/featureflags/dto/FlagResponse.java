package com.example.featureflags.dto;

import com.example.featureflags.domain.FlagState;
import com.example.featureflags.entity.ConditionEntity;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.entity.RuleEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FlagResponse(
        UUID id,
        String name,
        String description,
        FlagState defaultState,
        boolean enabled,
        List<RuleDto> rules,
        long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static FlagResponse from(FlagEntity entity) {
        List<RuleDto> rules = entity.getRules().stream()
                .map(FlagResponse::toRuleDto)
                .toList();
        return new FlagResponse(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getDefaultState(),
                entity.isEnabled(),
                rules,
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private static RuleDto toRuleDto(RuleEntity rule) {
        List<ConditionDto> conditions = rule.getConditions().stream()
                .map(FlagResponse::toConditionDto)
                .toList();
        return new RuleDto(
                rule.getPriority(),
                rule.getDescription(),
                rule.getState(),
                rule.getRolloutPercentage(),
                conditions);
    }

    private static ConditionDto toConditionDto(ConditionEntity condition) {
        return new ConditionDto(
                condition.getAttribute(),
                condition.getOperator(),
                List.copyOf(condition.getValues()));
    }
}
