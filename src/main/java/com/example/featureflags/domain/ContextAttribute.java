package com.example.featureflags.domain;

/**
 * Attributes of a user/evaluation context that rules can match against.
 */
public enum ContextAttribute {
    USER_ID,
    SUBSCRIPTION_TIER,
    REGION
}
