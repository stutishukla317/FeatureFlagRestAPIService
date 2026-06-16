package com.example.featureflags.dto;

import com.example.featureflags.domain.FlagState;

/**
 * Result of evaluating a flag for a given context.
 *
 * @param flag    the flag name
 * @param enabled convenience boolean (true when state == ON)
 * @param state   the resolved state (ON/OFF)
 * @param reason  machine-readable explanation of why this state was chosen
 * @param detail  human-readable detail (e.g. which rule matched)
 */
public record EvaluationResponse(
        String flag,
        boolean enabled,
        FlagState state,
        EvaluationReason reason,
        String detail
) {
    public enum EvaluationReason {
        RULE_MATCH,
        DEFAULT,
        FLAG_DISABLED,
        FALLBACK_STALE_CACHE,
        FALLBACK_DB_UNAVAILABLE
    }

    public static EvaluationResponse of(String flag, FlagState state, EvaluationReason reason, String detail) {
        return new EvaluationResponse(flag, state.asBoolean(), state, reason, detail);
    }
}
