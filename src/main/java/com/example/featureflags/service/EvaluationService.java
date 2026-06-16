package com.example.featureflags.service;

import com.example.featureflags.domain.EvaluationContext;
import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.EvaluationRequest;
import com.example.featureflags.dto.EvaluationResponse;
import com.example.featureflags.dto.EvaluationResponse.EvaluationReason;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Orchestrates flag evaluation: resolves the definition via the cache and applies
 * the {@link EvaluationEngine}. When the database is unavailable on a cache miss,
 * it degrades gracefully instead of failing the request.
 */
@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    private final FlagCacheService cacheService;
    private final EvaluationEngine engine;

    public EvaluationService(FlagCacheService cacheService, EvaluationEngine engine) {
        this.cacheService = cacheService;
        this.engine = engine;
    }

    public EvaluationResponse evaluate(String flagName, EvaluationRequest request) {
        EvaluationContext context = new EvaluationContext(
                request.userId(),
                request.subscriptionTier(),
                request.region());

        FlagDefinition definition;
        try {
            definition = cacheService.get(flagName);
        } catch (DataAccessException dbError) {
            return degradeGracefully(flagName, context, dbError);
        }
        return engine.evaluate(definition, context);
    }

    /**
     * Database is unreachable on a cache miss. Serve a stale snapshot if we have one,
     * otherwise fail closed (OFF) so a flag outage never enables risky features.
     */
    private EvaluationResponse degradeGracefully(String flagName, EvaluationContext context,
                                                 DataAccessException dbError) {
        Optional<FlagDefinition> stale = cacheService.peek(flagName);
        if (stale.isPresent()) {
            log.warn("Database unavailable for flag '{}'; serving stale cached definition", flagName, dbError);
            EvaluationResponse base = engine.evaluate(stale.get(), context);
            return new EvaluationResponse(base.flag(), base.enabled(), base.state(),
                    EvaluationReason.FALLBACK_STALE_CACHE,
                    "Database unavailable; served last-known cached definition (" + base.detail() + ")");
        }
        log.warn("Database unavailable and no cached definition for flag '{}'; failing closed to OFF",
                flagName, dbError);
        return EvaluationResponse.of(flagName, FlagState.OFF, EvaluationReason.FALLBACK_DB_UNAVAILABLE,
                "Database unavailable and no cached value; defaulted to OFF (fail-closed)");
    }
}
