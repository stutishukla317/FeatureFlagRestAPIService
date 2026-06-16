package com.example.featureflags.domain;

/**
 * The boolean-style state a flag can resolve to.
 */
public enum FlagState {
    ON,
    OFF;

    public boolean asBoolean() {
        return this == ON;
    }
}
