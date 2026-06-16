package com.example.featureflags.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The user context supplied when evaluating a flag.
 */
public record EvaluationRequest(
        @NotBlank(message = "userId is required")
        @Size(max = 256, message = "userId must be at most 256 characters")
        String userId,

        @Size(max = 100, message = "subscriptionTier must be at most 100 characters")
        String subscriptionTier,

        @Size(max = 100, message = "region must be at most 100 characters")
        String region
) {
}
