package com.example.featureflags.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

/**
 * Computes a stable, uniformly-distributed bucket in [0, 100) for a (flag, user) pair.
 *
 * <p>The flag name is mixed into the hash so that two flags with the same rollout
 * percentage do not expose the feature to the exact same cohort of users. The hash
 * is deterministic: the same flag + user always lands in the same bucket, so a user's
 * experience is stable across requests and process restarts.
 */
@Component
public class RolloutHasher {

    /**
     * @return a bucket in the range [0, 100).
     */
    public int bucketFor(String flagName, String userId) {
        byte[] digest = sha256(flagName + ":" + userId);
        // Take the first 8 bytes as an unsigned-ish long, then map to [0,100).
        long value = 0;
        for (int i = 0; i < 8; i++) {
            value = (value << 8) | (digest[i] & 0xFF);
        }
        long positive = value & Long.MAX_VALUE;
        return (int) (positive % 100);
    }

    /**
     * @return true when the user falls within the given rollout percentage [0, 100].
     */
    public boolean isInRollout(String flagName, String userId, int percentage) {
        if (percentage <= 0) {
            return false;
        }
        if (percentage >= 100) {
            return true;
        }
        return bucketFor(flagName, userId) < percentage;
    }

    private byte[] sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
