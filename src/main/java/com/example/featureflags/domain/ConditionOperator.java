package com.example.featureflags.domain;

import java.util.Collection;
import java.util.Locale;

/**
 * Operators used to compare a context attribute against a rule's expected values.
 * Comparisons are case-insensitive to keep client payloads forgiving.
 */
public enum ConditionOperator {
    EQUALS {
        @Override
        public boolean matches(String actual, Collection<String> expected) {
            return actual != null && expected.stream().anyMatch(v -> equalsIgnoreCase(actual, v));
        }
    },
    NOT_EQUALS {
        @Override
        public boolean matches(String actual, Collection<String> expected) {
            return !EQUALS.matches(actual, expected);
        }
    },
    IN {
        @Override
        public boolean matches(String actual, Collection<String> expected) {
            return actual != null && expected.stream().anyMatch(v -> equalsIgnoreCase(actual, v));
        }
    },
    NOT_IN {
        @Override
        public boolean matches(String actual, Collection<String> expected) {
            return !IN.matches(actual, expected);
        }
    };

    public abstract boolean matches(String actual, Collection<String> expected);

    private static boolean equalsIgnoreCase(String a, String b) {
        return a.toLowerCase(Locale.ROOT).equals(b == null ? null : b.toLowerCase(Locale.ROOT));
    }
}
