package com.example.featureflags.dto;

import com.example.featureflags.domain.ConditionOperator;
import com.example.featureflags.domain.ContextAttribute;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ConditionDto(
        @NotNull(message = "condition.attribute is required") ContextAttribute attribute,
        @NotNull(message = "condition.operator is required") ConditionOperator operator,
        @NotEmpty(message = "condition.values must contain at least one value") List<String> values
) {
}
