package com.example.featureflags.config;

import com.example.featureflags.domain.FlagDefinition;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {

    public static final String FLAG_CACHE = "flagDefinitions";

    /**
     * Dedicated Caffeine cache for resolved flag snapshots. Entries are invalidated
     * explicitly on writes; the TTL is only a safety net against missed invalidations.
     */
    @Bean
    public Cache<String, FlagDefinition> flagDefinitionCache(
            @Value("${feature-flags.cache.maximum-size:10000}") long maximumSize,
            @Value("${feature-flags.cache.ttl-minutes:10}") long ttlMinutes) {
        return Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(Duration.ofMinutes(ttlMinutes))
                .recordStats()
                .build();
    }
}
