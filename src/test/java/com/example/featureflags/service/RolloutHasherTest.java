package com.example.featureflags.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RolloutHasherTest {

    private final RolloutHasher hasher = new RolloutHasher();

    @Test
    @DisplayName("bucket is always within [0, 100)")
    void bucketInRange() {
        for (int i = 0; i < 5_000; i++) {
            int bucket = hasher.bucketFor("flag", "user-" + i);
            assertThat(bucket).isBetween(0, 99);
        }
    }

    @Test
    @DisplayName("same flag + user always yields the same bucket")
    void deterministic() {
        int first = hasher.bucketFor("checkout", "user-42");
        for (int i = 0; i < 100; i++) {
            assertThat(hasher.bucketFor("checkout", "user-42")).isEqualTo(first);
        }
    }

    @Test
    @DisplayName("flag name is mixed in, so the same user buckets differently per flag")
    void flagNameSalt() {
        // Find at least one user whose bucket differs between two flags.
        boolean foundDifference = false;
        for (int i = 0; i < 100 && !foundDifference; i++) {
            String user = "user-" + i;
            if (hasher.bucketFor("flag-a", user) != hasher.bucketFor("flag-b", user)) {
                foundDifference = true;
            }
        }
        assertThat(foundDifference).isTrue();
    }

    @Test
    @DisplayName("isInRollout honours boundaries")
    void rolloutBoundaries() {
        assertThat(hasher.isInRollout("f", "u", 0)).isFalse();
        assertThat(hasher.isInRollout("f", "u", 100)).isTrue();
    }
}
