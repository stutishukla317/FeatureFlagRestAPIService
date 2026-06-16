package com.example.featureflags.dto;

import com.example.featureflags.domain.FlagState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record FlagRequest(
        @NotBlank(message = "name is required")
        @Size(max = 200, message = "name must be at most 200 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
                message = "name may only contain letters, digits, '.', '_' and '-'")
        String name,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        @NotNull(message = "defaultState is required (ON or OFF)")
        FlagState defaultState,

        Boolean enabled,

        @Valid List<RuleDto> rules
) {
    public boolean enabledOrDefault() {
        return enabled == null || enabled;
    }

    public List<RuleDto> rules() {
        return rules == null ? List.of() : rules;
    }
}
