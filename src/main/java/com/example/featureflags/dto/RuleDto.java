package com.example.featureflags.dto;

import com.example.featureflags.domain.FlagState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record RuleDto(
        @NotNull(message = "rule.priority is required") Integer priority,
        String description,
        @NotNull(message = "rule.state is required") FlagState state,
        @Min(value = 0, message = "rolloutPercentage must be >= 0")
        @Max(value = 100, message = "rolloutPercentage must be <= 100")
        Integer rolloutPercentage,
        @Valid List<ConditionDto> conditions
) {
    public List<ConditionDto> conditions() {
        return conditions == null ? List.of() : conditions;
    }
}
