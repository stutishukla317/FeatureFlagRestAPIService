package com.example.featureflags.service;

import static com.example.featureflags.support.Flags.flag;
import static com.example.featureflags.support.Flags.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.EvaluationRequest;
import com.example.featureflags.dto.EvaluationResponse;
import com.example.featureflags.dto.EvaluationResponse.EvaluationReason;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

@ExtendWith(MockitoExtension.class)
class EvaluationServiceTest {

    @Mock
    private FlagCacheService cacheService;

    private EvaluationService service;

    private final EvaluationRequest request = new EvaluationRequest("user-1", "PREMIUM", "EU");

    @BeforeEach
    void setUp() {
        service = new EvaluationService(cacheService, new EvaluationEngine(new RolloutHasher()));
    }

    @Test
    @DisplayName("delegates to the engine for a cached/available flag")
    void normalEvaluation() {
        FlagDefinition def = flag("f", FlagState.OFF, rule(10, FlagState.ON));
        when(cacheService.get("f")).thenReturn(def);

        EvaluationResponse result = service.evaluate("f", request);

        assertThat(result.state()).isEqualTo(FlagState.ON);
        assertThat(result.reason()).isEqualTo(EvaluationReason.RULE_MATCH);
    }

    @Test
    @DisplayName("DB unavailable but stale cache present -> serve stale snapshot")
    void fallbackToStaleCache() {
        FlagDefinition stale = flag("f", FlagState.ON);
        when(cacheService.get("f")).thenThrow(new DataAccessResourceFailureException("db down"));
        when(cacheService.peek("f")).thenReturn(Optional.of(stale));

        EvaluationResponse result = service.evaluate("f", request);

        assertThat(result.state()).isEqualTo(FlagState.ON);
        assertThat(result.reason()).isEqualTo(EvaluationReason.FALLBACK_STALE_CACHE);
    }

    @Test
    @DisplayName("DB unavailable and nothing cached -> fail closed to OFF")
    void failClosedWhenNothingCached() {
        when(cacheService.get("f")).thenThrow(new DataAccessResourceFailureException("db down"));
        when(cacheService.peek("f")).thenReturn(Optional.empty());

        EvaluationResponse result = service.evaluate("f", request);

        assertThat(result.state()).isEqualTo(FlagState.OFF);
        assertThat(result.enabled()).isFalse();
        assertThat(result.reason()).isEqualTo(EvaluationReason.FALLBACK_DB_UNAVAILABLE);
    }
}
