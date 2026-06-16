package com.example.featureflags.domain;

/**
 * Normalised user context used during evaluation.
 */
public record EvaluationContext(
        String userId,
        String subscriptionTier,
        String region
) {
    public String valueOf(ContextAttribute attribute) {
        return switch (attribute) {
            case USER_ID -> userId;
            case SUBSCRIPTION_TIER -> subscriptionTier;
            case REGION -> region;
        };
    }
}
